package com.nexusbank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.nexusbank.domain.entity.*;
import com.nexusbank.domain.enums.RoleName;
import com.nexusbank.repository.RiskRuleRepository;
import com.nexusbank.repository.TransactionRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RiskEngineServiceTest {
    private final RiskRuleRepository rules = mock(RiskRuleRepository.class);
    private final TransactionRepository transactions = mock(TransactionRepository.class);
    private final RiskEngineService engine = new RiskEngineService(rules, transactions);
    private Account sender;
    private Account receiver;

    @BeforeEach
    void setUp() {
        sender = account("NX-A");
        receiver = account("NX-B");
    }

    @Test
    void amountAtThresholdPasses() {
        givenRules(rule("AMOUNT_THRESHOLD", true, "100000", null, 45));

        assertThat(engine.evaluateTransfer(sender, receiver, new BigDecimal("100000")).isHeld()).isFalse();
    }

    @Test
    void amountAboveThresholdIsHeld() {
        givenRules(rule("AMOUNT_THRESHOLD", true, "100000", null, 45));

        var result = engine.evaluateTransfer(sender, receiver, new BigDecimal("100000.01"));

        assertThat(result.isHeld()).isTrue();
        assertThat(result.totalScore()).isEqualTo(45);
    }

    @Test
    void disabledRuleIsIgnored() {
        givenRules(rule("AMOUNT_THRESHOLD", false, "1", null, 45));

        assertThat(engine.evaluateTransfer(sender, receiver, BigDecimal.TEN).isHeld()).isFalse();
    }

    @Test
    void velocityHoldsOnceTheLimitIsReached() {
        givenRules(rule("VELOCITY_CHECK", true, null, 3, 35));
        when(transactions.countRecentBySender(any(), any())).thenReturn(3L);

        assertThat(engine.evaluateTransfer(sender, receiver, BigDecimal.TEN).isHeld()).isTrue();
    }

    @Test
    void knownRecipientIsNotFlaggedAsFirstTime() {
        givenRules(rule("FIRST_TIME_RECIPIENT", true, "25000", null, 40));
        when(transactions.existsPriorCompletedTransfer(sender.getId(), receiver.getId())).thenReturn(true);

        assertThat(engine.evaluateTransfer(sender, receiver, new BigDecimal("90000")).isHeld()).isFalse();
    }

    @Test
    void scoreIsCappedAt100() {
        givenRules(rule("AMOUNT_THRESHOLD", true, "1", null, 70), rule("FIRST_TIME_RECIPIENT", true, "1", null, 70));

        var result = engine.evaluateTransfer(sender, receiver, BigDecimal.TEN);

        assertThat(result.triggeredRules()).hasSize(2);
        assertThat(result.totalScore()).isEqualTo(100);
    }

    private void givenRules(RiskRule... list) {
        when(rules.findAllByOrderByRuleCodeAsc()).thenReturn(List.of(list));
    }

    private static RiskRule rule(String code, boolean enabled, String threshold, Integer count, int points) {
        return new RiskRule(UUID.randomUUID(), code, code, code, enabled,
                threshold == null ? null : new BigDecimal(threshold), count, 5, points, Instant.now());
    }

    private static Account account(String number) {
        User user = new User(UUID.randomUUID(), "Name " + number, number + "@test", "hash",
                new Role(UUID.randomUUID(), RoleName.CUSTOMER, "c"), Instant.now());
        return new Account(UUID.randomUUID(), user, number, "Test", new BigDecimal("500000"), Instant.now());
    }
}
