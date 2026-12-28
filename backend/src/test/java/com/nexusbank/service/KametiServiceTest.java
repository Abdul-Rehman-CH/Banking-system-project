package com.nexusbank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.nexusbank.domain.entity.*;
import com.nexusbank.domain.enums.*;
import com.nexusbank.dto.BankingDtos.*;
import com.nexusbank.repository.*;
import com.nexusbank.security.NexusUserDetails;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Kameti rules, run against small in-memory repositories. */
class KametiServiceTest {
    private final List<KametiCircle> circles = new ArrayList<>();
    private final List<KametiMember> members = new ArrayList<>();
    private final List<Account> accounts = new ArrayList<>();
    private final List<Transaction> transactions = new ArrayList<>();
    private final List<User> users = new ArrayList<>();
    private final Role customer = new Role(UUID.randomUUID(), RoleName.CUSTOMER, "customer");
    private KametiService service;

    @BeforeEach
    void setUp() {
        service = new KametiService(
                repo(KametiCircleRepository.class, circles), repo(KametiMemberRepository.class, members),
                repo(KametiContributionRepository.class, new ArrayList<>()), repo(AccountRepository.class, accounts),
                repo(TransactionRepository.class, transactions), repo(UserRepository.class, users),
                mock(TraceService.class), mock(LedgerService.class), mock(NotificationAdapter.class));
        users.add(new User(UUID.randomUUID(), "Admin", "admin@test", "hash",
                new Role(UUID.randomUUID(), RoleName.ADMIN, "admin"), Instant.now()));
    }

    @Test
    @DisplayName("A user can create only one group")
    void onlyOneGroupPerCreator() {
        NexusUserDetails user = person("100000");
        service.createGroup(request(1000, 3), user);

        assertThatThrownBy(() -> service.createGroup(request(1000, 3), user)).hasMessageContaining("only one");
    }

    @Test
    @DisplayName("A user can be in at most 8 groups")
    void atMostEightGroups() {
        NexusUserDetails joiner = person("100000");
        for (int i = 0; i < 8; i++) {
            service.joinGroup(newGroup(1000, 3), joiner);
        }
        UUID ninth = newGroup(1000, 3);

        assertThatThrownBy(() -> service.joinGroup(ninth, joiner)).hasMessageContaining("at most 8");
        assertThatThrownBy(() -> service.createGroup(request(1000, 2), joiner)).hasMessageContaining("at most 8");
    }

    @Test
    @DisplayName("Joining twice and joining a full group are rejected")
    void rejectsDuplicateAndLateJoins() {
        NexusUserDetails creator = person("100000");
        UUID group = service.createGroup(request(1000, 2), creator).circleId();
        assertThatThrownBy(() -> service.joinGroup(group, creator)).hasMessageContaining("already a member");

        service.joinGroup(group, person("100000"));
        assertThatThrownBy(() -> service.joinGroup(group, person("100000"))).hasMessageContaining("no longer accepting");
    }

    @Test
    @DisplayName("Auto-pays at exactly 2x the combined dues")
    void autoPaysAtThreshold() {
        NexusUserDetails creator = person("100000");
        NexusUserDetails joiner = person("20000");
        UUID group = service.createGroup(request(10000, 2), creator).circleId();
        service.joinGroup(group, joiner);

        // The group of two is now full and paid, so it has already moved on to cycle 2.
        assertThat(balance(joiner)).isEqualByComparingTo("10000");
    }

    @Test
    @DisplayName("Below 2x the due is left pending and nothing is debited")
    void pendingBelowThreshold() {
        NexusUserDetails joiner = person("19999.99");
        UUID group = newGroup(10000, 2);
        service.joinGroup(group, joiner);

        assertThat(status(group, joiner)).isEqualTo(ContributionStatus.PENDING_APPROVAL);
        assertThat(balance(joiner)).isEqualByComparingTo("19999.99");
        assertThat(service.getOverview(joiner).pendingApprovals()).hasSize(1);
    }

    @Test
    @DisplayName("The threshold counts every group the user is in")
    void thresholdCombinesAllGroups() {
        NexusUserDetails joiner = person("29999");
        service.joinGroup(newGroup(5000, 3), joiner);
        UUID second = newGroup(10000, 2);
        service.joinGroup(second, joiner);

        assertThat(status(second, joiner)).isEqualTo(ContributionStatus.PENDING_APPROVAL);
        assertThat(service.getOverview(joiner).autoPayThreshold()).isEqualByComparingTo("30000");
    }

    @Test
    @DisplayName("Approval pays the pool out and opens the next cycle")
    void approvalPaysOutAndAdvances() {
        NexusUserDetails creator = person("100000");
        NexusUserDetails joiner = person("15000");
        UUID group = service.createGroup(request(10000, 2), creator).circleId();
        service.joinGroup(group, joiner);

        KametiCircleDto after = service.contribute(group, payment(joiner), joiner);

        assertThat(balance(creator)).isEqualByComparingTo("110000");
        assertThat(balance(joiner)).isEqualByComparingTo("5000");
        assertThat(after.currentCycle()).isEqualTo(2);
        assertThat(after.nextDueDate()).isEqualTo(LocalDate.now().plusMonths(1));
    }

    @Test
    @DisplayName("A replayed request ID does not charge twice")
    void replayIsIdempotent() {
        NexusUserDetails joiner = person("15000");
        UUID group = newGroup(10000, 2);
        service.joinGroup(group, joiner);
        KametiContributeRequest once = payment(joiner);

        service.contribute(group, once, joiner);
        service.contribute(group, once, joiner);

        assertThat(balance(joiner)).isEqualByComparingTo("5000");
    }

    @Test
    @DisplayName("The scheduler collects nothing before the due date")
    void nothingCollectedEarly() {
        NexusUserDetails creator = person("100000");
        UUID group = service.createGroup(request(1000, 2), creator).circleId();
        service.joinGroup(group, person("100000"));
        BigDecimal before = balance(creator);

        service.processDueCycle(group);

        assertThat(balance(creator)).isEqualByComparingTo(before);
    }

    @Test
    @DisplayName("The group completes after every member has had a turn")
    void completesAfterLastTurn() {
        NexusUserDetails creator = person("100000");
        NexusUserDetails joiner = person("100000");
        UUID group = service.createGroup(request(1000, 2), creator).circleId();
        service.joinGroup(group, joiner);
        circle(group).openCycle(2, LocalDate.now(), "Cycle 2");

        service.processDueCycle(group);

        assertThat(circle(group).getStatus()).isEqualTo("COMPLETED");
        assertThat(balance(creator)).isEqualByComparingTo("100000");
        assertThat(balance(joiner)).isEqualByComparingTo("100000");
        assertThat(service.getOverview(joiner).activeGroupCount()).isZero();
    }

    @Test
    @DisplayName("Non-members cannot see a group, and members pay only from their own account")
    void accessControl() {
        NexusUserDetails creator = person("100000");
        NexusUserDetails joiner = person("15000");
        UUID group = service.createGroup(request(10000, 2), creator).circleId();
        service.joinGroup(group, joiner);

        assertThatThrownBy(() -> service.getCircle(group, person("1"))).hasMessageContaining("not a registered member");
        assertThatThrownBy(() -> service.contribute(group, payment(creator), joiner)).hasMessageContaining("own account");
    }

    // ---------------------------------------------------------------- helpers

    private NexusUserDetails person(String balance) {
        User user = new User(UUID.randomUUID(), "User " + users.size(), "u" + users.size() + "@test", "hash",
                customer, Instant.now());
        users.add(user);
        accounts.add(new Account(UUID.randomUUID(), user, "NX-T-" + accounts.size(), "Test",
                new BigDecimal(balance), Instant.now()));
        return new NexusUserDetails(user);
    }

    private UUID newGroup(int monthly, int seats) {
        return service.createGroup(request(monthly, seats), person("1000000")).circleId();
    }

    private static KametiCreateRequest request(int monthly, int seats) {
        return new KametiCreateRequest("Test group", BigDecimal.valueOf(monthly), seats);
    }

    private Account account(NexusUserDetails who) {
        return accounts.stream().filter(a -> a.getOwner().getId().equals(who.getUserId())).findFirst().orElseThrow();
    }

    private BigDecimal balance(NexusUserDetails who) {
        return account(who).getBalance();
    }

    private KametiContributeRequest payment(NexusUserDetails who) {
        return new KametiContributeRequest(UUID.randomUUID(), account(who).getId());
    }

    private ContributionStatus status(UUID group, NexusUserDetails who) {
        return members.stream()
                .filter(m -> m.getCircle().getId().equals(group) && m.getUser().getId().equals(who.getUserId()))
                .findFirst().orElseThrow().getContributionStatus();
    }

    private KametiCircle circle(UUID id) {
        return circles.stream().filter(c -> c.getId().equals(id)).findFirst().orElseThrow();
    }

    private static UUID idOf(Object entity) {
        try {
            return (UUID) entity.getClass().getMethod("getId").invoke(entity);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Implements only the repository methods KametiService uses. */
    @SuppressWarnings("unchecked")
    private <T> T repo(Class<T> type, List<?> store) {
        List<Object> rows = (List<Object>) store;
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) ->
                switch (method.getName()) {
                    case "save" -> {
                        if (!rows.contains(args[0])) {
                            rows.add(args[0]);
                        }
                        yield args[0];
                    }
                    case "findById", "findByIdForUpdate" -> rows.stream().filter(r -> idOf(r).equals(args[0])).findFirst();
                    case "findAllByOrderByCreatedAtAsc" -> new ArrayList<>(rows);
                    case "findByStatusOrderByCreatedAtAsc" -> circles.stream().filter(c -> c.getStatus().equals(args[0])).toList();
                    case "existsByCreatorId" -> circles.stream()
                            .anyMatch(c -> c.getCreator() != null && c.getCreator().getId().equals(args[0]));
                    case "findByCircleIdOrderByPayoutOrderAsc" -> members.stream()
                            .filter(m -> m.getCircle().getId().equals(args[0]))
                            .sorted(Comparator.comparingInt(KametiMember::getPayoutOrder)).toList();
                    case "findByCircleIdAndUserId" -> members.stream()
                            .filter(m -> m.getCircle().getId().equals(args[0]) && m.getUser().getId().equals(args[1]))
                            .findFirst();
                    case "findAllByUserId" -> members.stream().filter(m -> m.getUser().getId().equals(args[0])).toList();
                    case "findOpenByUserId" -> members.stream()
                            .filter(m -> m.getUser().getId().equals(args[0]) && !m.getCircle().getStatus().equals("COMPLETED"))
                            .toList();
                    case "findActiveIdsByOwner" -> accounts.stream()
                            .filter(a -> a.getOwner().getId().equals(args[0])).map(Account::getId).toList();
                    case "findByRequestId" -> transactions.stream().filter(t -> t.getRequestId().equals(args[0])).findFirst();
                    case "findFirstByRoleNameOrderByCreatedAtAsc" -> users.stream()
                            .filter(u -> u.getRole().getName() == args[0]).findFirst();
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }
}
