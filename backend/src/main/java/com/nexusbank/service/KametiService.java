package com.nexusbank.service;

import com.nexusbank.domain.entity.*;
import com.nexusbank.domain.enums.*;
import com.nexusbank.dto.BankingDtos.*;
import com.nexusbank.exception.NexusException;
import com.nexusbank.repository.*;
import com.nexusbank.security.NexusUserDetails;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Kameti (rotating savings) groups. Each cycle every member pays the monthly amount into the group's
 * pool account, and the whole pool goes to one member in join order.
 *
 * Row locks are always taken in this order: user, circle, accounts (sorted by ID), ledger.
 */
@Service
public class KametiService {
    public static final int MAX_GROUPS_PER_USER = 8;
    /** Auto-pay needs a balance of at least this many times the user's combined monthly amounts. */
    private static final BigDecimal AUTO_PAY_MULTIPLIER = BigDecimal.valueOf(2);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final KametiCircleRepository circleRepository;
    private final KametiMemberRepository memberRepository;
    private final KametiContributionRepository contributionRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final TraceService traceService;
    private final LedgerService ledgerService;
    private final NotificationAdapter notificationAdapter;

    public KametiService(
            KametiCircleRepository circleRepository,
            KametiMemberRepository memberRepository,
            KametiContributionRepository contributionRepository,
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            UserRepository userRepository,
            TraceService traceService,
            LedgerService ledgerService,
            NotificationAdapter notificationAdapter) {
        this.circleRepository = circleRepository;
        this.memberRepository = memberRepository;
        this.contributionRepository = contributionRepository;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.traceService = traceService;
        this.ledgerService = ledgerService;
        this.notificationAdapter = notificationAdapter;
    }

    // ---------------------------------------------------------------- reads

    /** The group shown on the dashboard: the user's oldest open one. Staff see the oldest group. */
    @Transactional(readOnly = true)
    public KametiCircleDto getPrimaryCircle(UUID currentUserId) {
        Optional<KametiCircle> circle = memberRepository.findOpenByUserId(currentUserId).stream()
                .map(KametiMember::getCircle)
                .findFirst();
        if (circle.isEmpty()) {
            RoleName role = userRepository.findById(currentUserId).map(u -> u.getRole().getName()).orElse(null);
            if (role == RoleName.ADMIN || role == RoleName.AUDITOR) {
                circle = circleRepository.findAllByOrderByCreatedAtAsc().stream().findFirst();
            }
        }
        return circle.map(c -> toDto(c, currentUserId)).orElse(null);
    }

    @Transactional(readOnly = true)
    public KametiOverviewDto getOverview(NexusUserDetails principal) {
        UUID userId = principal.getUserId();
        boolean customer = principal.getRole() == RoleName.CUSTOMER;
        List<KametiMember> mine = memberRepository.findAllByUserId(userId);
        List<KametiMember> open = memberRepository.findOpenByUserId(userId);
        Set<UUID> myCircleIds = new HashSet<>();
        mine.forEach(m -> myCircleIds.add(m.getCircle().getId()));

        List<KametiGroupDto> myGroups = customer
                ? mine.stream().map(m -> toGroupDto(m.getCircle(), m.getContributionStatus())).toList()
                : circleRepository.findAllByOrderByCreatedAtAsc().stream().map(c -> toGroupDto(c, null)).toList();

        List<KametiGroupDto> joinable = customer
                ? circleRepository.findByStatusOrderByCreatedAtAsc("FORMING").stream()
                        .filter(c -> !myCircleIds.contains(c.getId()))
                        .map(c -> toGroupDto(c, null))
                        .toList()
                : List.of();

        List<KametiDueDto> pending = open.stream()
                .filter(m -> m.getContributionStatus() == ContributionStatus.PENDING_APPROVAL)
                .map(m -> new KametiDueDto(m.getCircle().getId(), m.getCircle().getName(),
                        m.getCircle().getMonthlyAmount(), m.getCircle().getCurrentCycleLabel(),
                        m.getCircle().getNextDueDate()))
                .toList();

        return new KametiOverviewDto(
                myGroups,
                joinable,
                pending,
                customer && !circleRepository.existsByCreatorId(userId) && open.size() < MAX_GROUPS_PER_USER,
                open.size(),
                MAX_GROUPS_PER_USER,
                autoPayThreshold(open));
    }

    /** Member names and statuses are visible to members and to staff only. */
    @Transactional(readOnly = true)
    public KametiCircleDto getCircle(UUID circleId, NexusUserDetails principal) {
        KametiCircle circle = circleRepository.findById(circleId).orElseThrow(KametiService::notFound);
        if (principal.getRole() == RoleName.CUSTOMER
                && memberRepository.findByCircleIdAndUserId(circleId, principal.getUserId()).isEmpty()) {
            throw new NexusException(HttpStatus.FORBIDDEN, "You are not a registered member of this Kameti circle");
        }
        return toDto(circle, principal.getUserId());
    }

    // ---------------------------------------------------------------- create and join

    /** The creator takes the first seat, so their own group counts towards the limit of 8. */
    @Transactional
    public KametiCircleDto createGroup(KametiCreateRequest req, NexusUserDetails principal) {
        User creator = lockUser(principal.getUserId());
        if (circleRepository.existsByCreatorId(creator.getId())) {
            throw new NexusException(HttpStatus.CONFLICT, "You have already created a Kameti group; each user can create only one");
        }
        enforceGroupLimit(creator.getId());

        User custodian = userRepository.findFirstByRoleNameOrderByCreatedAtAsc(RoleName.ADMIN)
                .orElseThrow(() -> new IllegalStateException("An ADMIN user is required to hold Kameti pool accounts"));
        String code = "KMT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        Account pool = accountRepository.save(new Account(
                UUID.randomUUID(), custodian, "NX-POOL-" + code.substring(4), "Kameti Escrow Pool " + code,
                BigDecimal.ZERO, now));
        KametiCircle circle = circleRepository.save(KametiCircle.forming(
                UUID.randomUUID(), code, req.name().trim(), req.monthlyAmount(), req.totalMembers(), pool, creator, now));
        addMember(circle, creator, 1);
        return toDto(circle, creator.getId());
    }

    /** Joining the last seat starts the group and collects the first cycle straight away. */
    @Transactional
    public KametiCircleDto joinGroup(UUID circleId, NexusUserDetails principal) {
        User user = lockUser(principal.getUserId());
        KametiCircle circle = circleRepository.findByIdForUpdate(circleId).orElseThrow(KametiService::notFound);
        if (memberRepository.findByCircleIdAndUserId(circleId, user.getId()).isPresent()) {
            throw new NexusException(HttpStatus.CONFLICT, "You are already a member of this group");
        }
        int joined = memberRepository.findByCircleIdOrderByPayoutOrderAsc(circleId).size();
        if (!"FORMING".equals(circle.getStatus()) || joined >= circle.getTotalMembers()) {
            throw new NexusException(HttpStatus.CONFLICT, "This group is no longer accepting members");
        }
        enforceGroupLimit(user.getId());
        addMember(circle, user, joined + 1);

        if (joined + 1 == circle.getTotalMembers()) {
            start(circle);
        }
        return toDto(circle, user.getId());
    }

    // ---------------------------------------------------------------- payments

    /** A payment the user makes or approves. It needs only enough balance, not the auto-pay multiple. */
    @Transactional
    public KametiCircleDto contribute(UUID circleId, KametiContributeRequest req, NexusUserDetails principal) {
        KametiCircle circle = circleRepository.findByIdForUpdate(circleId).orElseThrow(KametiService::notFound);
        KametiMember member = memberRepository.findByCircleIdAndUserId(circleId, principal.getUserId())
                .orElseThrow(() -> new NexusException(HttpStatus.FORBIDDEN, "You are not a registered member of this Kameti circle"));

        Optional<Transaction> existing = transactionRepository.findByRequestId(req.requestId());
        if (existing.isPresent()) {
            if (!existing.get().getCreatedBy().getId().equals(principal.getUserId())) {
                throw new NexusException(HttpStatus.FORBIDDEN, "Request ID has already been used");
            }
            return toDto(circle, principal.getUserId());
        }
        if (!"ACTIVE".equals(circle.getStatus())) {
            throw new NexusException(HttpStatus.CONFLICT, "This group is not collecting contributions");
        }
        if (member.getContributionStatus() == ContributionStatus.PAID) {
            throw new NexusException(HttpStatus.CONFLICT, "Your contribution for the current cycle is already paid");
        }

        List<KametiMember> members = memberRepository.findByCircleIdOrderByPayoutOrderAsc(circleId);
        Set<UUID> ids = new HashSet<>();
        ids.add(req.sourceAccountId());
        ids.add(circle.getPoolAccount().getId());
        recipient(circle, members).ifPresent(r -> primaryAccountId(r).ifPresent(ids::add));
        Map<UUID, Account> accounts = lockAccounts(ids);

        Account source = accounts.get(req.sourceAccountId());
        if (!source.getOwner().getId().equals(principal.getUserId())) {
            throw new NexusException(HttpStatus.FORBIDDEN, "You can only contribute from your own account");
        }
        if (source.getStatus() != AccountStatus.ACTIVE) {
            throw new NexusException(HttpStatus.BAD_REQUEST, "Account is not active");
        }
        if (source.getBalance().compareTo(circle.getMonthlyAmount()) < 0) {
            throw new NexusException(HttpStatus.BAD_REQUEST,
                    "Insufficient balance to make PKR " + circle.getMonthlyAmount() + " Kameti contribution");
        }

        pay(circle, member, source, accounts.get(circle.getPoolAccount().getId()),
                req.requestId(), principal.getEmail(), principal.getRole().name());
        settleIfComplete(circle, members, accounts);
        return toDto(circle, principal.getUserId());
    }

    /** Called by the scheduler: collects dues that have fallen due and retries any waiting payout. */
    @Transactional
    public void processDueCycle(UUID circleId) {
        KametiCircle circle = circleRepository.findByIdForUpdate(circleId).orElseThrow(KametiService::notFound);
        if (!"ACTIVE".equals(circle.getStatus()) || circle.getNextDueDate().isAfter(LocalDate.now())) {
            return;
        }
        collect(circle, memberRepository.findByCircleIdOrderByPayoutOrderAsc(circleId));
    }

    @Transactional(readOnly = true)
    public List<UUID> activeCircleIds() {
        return circleRepository.findByStatusOrderByCreatedAtAsc("ACTIVE").stream().map(KametiCircle::getId).toList();
    }

    private void start(KametiCircle circle) {
        List<KametiMember> members = memberRepository.findByCircleIdOrderByPayoutOrderAsc(circle.getId());
        LocalDate today = LocalDate.now();
        for (KametiMember m : members) {
            m.setPayoutMonthLabel(today.plusMonths(m.getPayoutOrder() - 1L).format(MONTH));
            m.setNextPayout(m.getPayoutOrder() == 1);
            memberRepository.save(m);
        }
        circle.openCycle(1, today, today.format(MONTH) + " Cycle");
        circleRepository.save(circle);
        collect(circle, members);
    }

    /**
     * Auto-pays every DUE member who can afford it; the rest are asked to approve.
     * Seeded demo circles contain members with no login, so they are never auto-collected.
     */
    private void collect(KametiCircle circle, List<KametiMember> members) {
        if (members.stream().anyMatch(m -> m.getUser() == null)) {
            return;
        }
        Map<UUID, UUID> primaryByUser = new HashMap<>();
        members.forEach(m -> primaryAccountId(m).ifPresent(id -> primaryByUser.put(m.getUser().getId(), id)));
        Set<UUID> ids = new HashSet<>(primaryByUser.values());
        ids.add(circle.getPoolAccount().getId());
        Map<UUID, Account> accounts = lockAccounts(ids);
        Account pool = accounts.get(circle.getPoolAccount().getId());

        for (KametiMember member : members) {
            if (member.getContributionStatus() != ContributionStatus.DUE) {
                continue;
            }
            User user = member.getUser();
            Account source = accounts.get(primaryByUser.get(user.getId()));
            BigDecimal threshold = autoPayThreshold(memberRepository.findOpenByUserId(user.getId()));
            if (source != null && user.getStatus() == UserStatus.ACTIVE && source.getBalance().compareTo(threshold) >= 0) {
                pay(circle, member, source, pool, UUID.randomUUID(), "kameti-autopay@nexusbank.internal", "SYSTEM");
            } else {
                member.setContributionStatus(ContributionStatus.PENDING_APPROVAL);
                memberRepository.save(member);
            }
        }
        settleIfComplete(circle, members, accounts);
    }

    private void pay(KametiCircle circle, KametiMember member, Account source, Account pool,
                     UUID requestId, String actorEmail, String actorRole) {
        BigDecimal amount = circle.getMonthlyAmount();
        source.debit(amount);
        pool.credit(amount);
        accountRepository.save(source);
        accountRepository.save(pool);

        Transaction tx = record(circle, source, pool, TransactionType.KAMETI_CONTRIBUTION, amount, requestId,
                member.getUser(), "contribution", actorEmail, actorRole);

        member.setContributionStatus(ContributionStatus.PAID);
        memberRepository.save(member);
        circle.addCollected(amount);
        circleRepository.save(circle);
        contributionRepository.save(new KametiContribution(
                UUID.randomUUID(), circle, member, tx, amount, circle.getCurrentCycleLabel(), tx.getCreatedAt()));
    }

    /** Once everyone has paid, pays the pool to this cycle's recipient and opens the next cycle. */
    private void settleIfComplete(KametiCircle circle, List<KametiMember> members, Map<UUID, Account> accounts) {
        if (members.stream().anyMatch(m -> m.getContributionStatus() != ContributionStatus.PAID)) {
            return;
        }
        Optional<KametiMember> recipient = recipient(circle, members);
        if (recipient.isEmpty() || recipient.get().getUser() == null) {
            return;
        }
        Account target = primaryAccountId(recipient.get()).map(accounts::get).orElse(null);
        Account pool = accounts.get(circle.getPoolAccount().getId());
        // No usable account, or a short pool (seeded data): leave the cycle open rather than fail the payment.
        if (target == null || pool.getBalance().compareTo(circle.getTargetAmount()) < 0) {
            return;
        }

        pool.debit(circle.getTargetAmount());
        target.credit(circle.getTargetAmount());
        accountRepository.save(pool);
        accountRepository.save(target);
        record(circle, pool, target, TransactionType.KAMETI_PAYOUT, circle.getTargetAmount(), UUID.randomUUID(),
                recipient.get().getUser(), "payout", "kameti-autopay@nexusbank.internal", "SYSTEM");

        int next = circle.getCurrentCycle() + 1;
        if (next > circle.getTotalMembers()) {
            members.forEach(m -> {
                m.setNextPayout(false);
                memberRepository.save(m);
            });
            circle.complete();
        } else {
            for (KametiMember m : members) {
                m.setContributionStatus(ContributionStatus.DUE);
                m.setNextPayout(m.getPayoutOrder() == next);
                memberRepository.save(m);
            }
            LocalDate due = circle.getNextDueDate().plusMonths(1);
            circle.openCycle(next, due, due.format(MONTH) + " Cycle");
        }
        circleRepository.save(circle);
    }

    /** Stores a RECORDED transaction with its trace events, ledger entry and notification. */
    private Transaction record(KametiCircle circle, Account from, Account to, TransactionType type, BigDecimal amount,
                               UUID requestId, User createdBy, String what, String actorEmail, String actorRole) {
        Transaction tx = new Transaction(
                UUID.randomUUID(), requestId, UUID.randomUUID(), "TX-" + (100000 + RANDOM.nextInt(900000)),
                from, to, type, amount, TransactionStatus.RECORDED,
                "Kameti " + what + " (" + circle.getCircleCode() + " - " + circle.getCurrentCycleLabel() + ")",
                0, createdBy, Instant.now().truncatedTo(ChronoUnit.MILLIS));
        transactionRepository.save(tx);
        traceService.recordEvent(tx, TraceEventType.REQUEST_RECEIVED, actorEmail, actorRole,
                Map.of("circleCode", circle.getCircleCode(), "amount", amount));
        traceService.recordEvent(tx, TraceEventType.REQUEST_VALIDATED, actorEmail, actorRole,
                Map.of("cycle", circle.getCurrentCycleLabel()));
        ledgerService.appendEntry(tx);
        traceService.recordEvent(tx, TraceEventType.LEDGER_RECORDED, "ledger-service@nexusbank.internal", "SYSTEM",
                Map.of("txCode", tx.getTxCode()));
        notificationAdapter.notifyStatus(tx, "Kameti " + what + " recorded on tamper-evident ledger.");
        return tx;
    }

    // ---------------------------------------------------------------- helpers

    private User lockUser(UUID userId) {
        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new NexusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private void enforceGroupLimit(UUID userId) {
        if (memberRepository.findOpenByUserId(userId).size() >= MAX_GROUPS_PER_USER) {
            throw new NexusException(HttpStatus.CONFLICT,
                    "You can be in at most " + MAX_GROUPS_PER_USER + " Kameti groups at a time");
        }
    }

    private void addMember(KametiCircle circle, User user, int order) {
        String initials = Arrays.stream(user.getFullName().trim().split("\\s+"))
                .limit(2)
                .map(p -> p.substring(0, 1).toUpperCase())
                .reduce("", String::concat);
        memberRepository.save(new KametiMember(UUID.randomUUID(), circle, user, user.getFullName(), initials,
                order, "Turn " + order, ContributionStatus.DUE, false));
    }

    /** The member's oldest active account: used for auto-pay and to receive payouts. */
    private Optional<UUID> primaryAccountId(KametiMember member) {
        return member.getUser() == null
                ? Optional.empty()
                : accountRepository.findActiveIdsByOwner(member.getUser().getId()).stream().findFirst();
    }

    private static Optional<KametiMember> recipient(KametiCircle circle, List<KametiMember> members) {
        return members.stream().filter(m -> m.getPayoutOrder() == circle.getCurrentCycle()).findFirst();
    }

    private Map<UUID, Account> lockAccounts(Set<UUID> ids) {
        Map<UUID, Account> locked = new HashMap<>();
        ids.stream().sorted().forEach(id -> locked.put(id, accountRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Account not found"))));
        return locked;
    }

    private static BigDecimal autoPayThreshold(List<KametiMember> openMemberships) {
        return openMemberships.stream()
                .map(m -> m.getCircle().getMonthlyAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .multiply(AUTO_PAY_MULTIPLIER);
    }

    private static NexusException notFound() {
        return new NexusException(HttpStatus.NOT_FOUND, "Kameti circle not found");
    }

    private KametiGroupDto toGroupDto(KametiCircle c, ContributionStatus myStatus) {
        return new KametiGroupDto(
                c.getId(), c.getCircleCode(), c.getName(), c.getMonthlyAmount(), c.getTotalMembers(),
                memberRepository.findByCircleIdOrderByPayoutOrderAsc(c.getId()).size(), c.getStatus(),
                c.getCreator() != null ? c.getCreator().getFullName() : "NexusBank demo",
                "ACTIVE".equals(c.getStatus()) ? c.getNextDueDate() : null,
                "ACTIVE".equals(c.getStatus()) ? myStatus : null);
    }

    private KametiCircleDto toDto(KametiCircle circle, UUID currentUserId) {
        List<KametiMember> members = memberRepository.findByCircleIdOrderByPayoutOrderAsc(circle.getId());
        int paidCount = (int) members.stream().filter(m -> m.getContributionStatus() == ContributionStatus.PAID).count();
        BigDecimal remaining = circle.getTargetAmount().subtract(circle.getCollectedAmount()).max(BigDecimal.ZERO);
        double pct = circle.getTargetAmount().compareTo(BigDecimal.ZERO) > 0
                ? circle.getCollectedAmount()
                .multiply(new BigDecimal("100"))
                .divide(circle.getTargetAmount(), 1, RoundingMode.HALF_UP)
                .doubleValue()
                : 0.0;

        String userTurn = members.stream()
                .filter(m -> m.getUser() != null && m.getUser().getId().equals(currentUserId))
                .map(KametiMember::getPayoutMonthLabel)
                .findFirst()
                .orElse("Member View");

        List<KametiMemberDto> memberDtos = members.stream()
                .map(m -> new KametiMemberDto(
                        m.getId(),
                        m.getDisplayName(),
                        m.getInitials(),
                        m.getPayoutOrder(),
                        m.getPayoutMonthLabel(),
                        m.getContributionStatus(),
                        m.isNextPayout(),
                        m.getUser() != null && m.getUser().getId().equals(currentUserId)
                ))
                .toList();

        return new KametiCircleDto(
                circle.getId(),
                circle.getCircleCode(),
                circle.getName(),
                circle.getTargetAmount(),
                circle.getMonthlyAmount(),
                circle.getTotalMembers(),
                paidCount,
                circle.getCollectedAmount(),
                remaining,
                pct,
                circle.getCurrentCycleLabel(),
                "FORMING".equals(circle.getStatus()) ? null : circle.getNextDueDate(),
                userTurn,
                circle.getPoolAccount().getAccountNumber(),
                memberDtos,
                circle.getStatus(),
                circle.getCurrentCycle()
        );
    }
}
