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
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class KametiService {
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

    @Transactional(readOnly = true)
    public KametiCircleDto getPrimaryCircle(UUID currentUserId) {
        List<KametiCircle> circles = circleRepository.findAllByOrderByCreatedAtAsc();
        if (circles.isEmpty()) {
            return null;
        }
        return toDto(circles.get(0), currentUserId);
    }

    @Transactional
    public KametiCircleDto contribute(UUID circleId, KametiContributeRequest req, NexusUserDetails principal) {
        Optional<Transaction> existing = transactionRepository.findByRequestId(req.requestId());
        if (existing.isPresent()) {
            return getPrimaryCircle(principal.getUserId());
        }

        KametiCircle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Kameti circle not found"));

        KametiMember member = memberRepository.findByCircleIdAndUserId(circleId, principal.getUserId())
                .orElseThrow(() -> new NexusException(HttpStatus.FORBIDDEN, "You are not a registered member of this Kameti circle"));

        if (member.getContributionStatus() == ContributionStatus.PAID) {
            throw new NexusException(HttpStatus.CONFLICT, "Your contribution for the current cycle is already paid");
        }

        UUID sourceId = req.sourceAccountId();
        UUID poolId = circle.getPoolAccount().getId();
        UUID firstId = sourceId.compareTo(poolId) < 0 ? sourceId : poolId;
        UUID secondId = firstId.equals(sourceId) ? poolId : sourceId;

        Account first = accountRepository.findByIdForUpdate(firstId)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Source account not found"));
        Account second = accountRepository.findByIdForUpdate(secondId)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Pool account not found"));

        Account source = first.getId().equals(sourceId) ? first : second;
        Account pool = first.getId().equals(poolId) ? first : second;

        if (!source.getOwner().getId().equals(principal.getUserId())) {
            throw new NexusException(HttpStatus.FORBIDDEN, "You can only contribute from your own account");
        }

        BigDecimal amount = circle.getMonthlyAmount();
        if (source.getBalance().compareTo(amount) < 0) {
            throw new NexusException(HttpStatus.BAD_REQUEST, "Insufficient balance to make PKR " + amount + " Kameti contribution");
        }

        User actor = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new NexusException(HttpStatus.UNAUTHORIZED, "User not found"));
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        source.debit(amount);
        pool.credit(amount);
        accountRepository.save(source);
        accountRepository.save(pool);

        Transaction tx = new Transaction(
                UUID.randomUUID(),
                req.requestId(),
                UUID.randomUUID(),
                "TX-" + (100000 + RANDOM.nextInt(900000)),
                source,
                pool,
                TransactionType.KAMETI_CONTRIBUTION,
                amount,
                TransactionStatus.RECORDED,
                "Kameti Circle contribution (" + circle.getCircleCode() + " - " + circle.getCurrentCycleLabel() + ")",
                0,
                actor,
                now
        );
        transactionRepository.save(tx);

        traceService.recordEvent(tx, TraceEventType.REQUEST_RECEIVED, actor.getEmail(), principal.getRole().name(),
                Map.of("circleCode", circle.getCircleCode(), "amount", amount));
        traceService.recordEvent(tx, TraceEventType.REQUEST_VALIDATED, actor.getEmail(), principal.getRole().name(),
                Map.of("member", member.getDisplayName(), "cycle", circle.getCurrentCycleLabel()));
        ledgerService.appendEntry(tx);
        traceService.recordEvent(tx, TraceEventType.LEDGER_RECORDED, "ledger-service@nexusbank.internal", "SYSTEM",
                Map.of("txCode", tx.getTxCode()));
        notificationAdapter.notifyStatus(tx, "Kameti Circle contribution recorded on tamper-evident ledger.");

        member.setContributionStatus(ContributionStatus.PAID);
        memberRepository.save(member);
        circle.addCollected(amount);
        circleRepository.save(circle);
        contributionRepository.save(new KametiContribution(
                UUID.randomUUID(),
                circle,
                member,
                tx,
                amount,
                circle.getCurrentCycleLabel(),
                now
        ));

        return toDto(circle, principal.getUserId());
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
                circle.getNextDueDate(),
                userTurn,
                circle.getPoolAccount().getAccountNumber(),
                memberDtos
        );
    }
}