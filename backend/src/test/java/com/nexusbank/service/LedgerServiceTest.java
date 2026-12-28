package com.nexusbank.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.nexusbank.domain.entity.*;
import com.nexusbank.domain.enums.*;
import com.nexusbank.repository.LedgerEntryRepository;
import com.nexusbank.repository.LedgerStateRepository;
import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LedgerServiceTest {
    private final List<LedgerEntry> stored = new ArrayList<>();
    private LedgerService ledger;

    @BeforeEach
    void setUp() throws Exception {
        LedgerEntryRepository entries = mock(LedgerEntryRepository.class);
        LedgerStateRepository states = mock(LedgerStateRepository.class);
        Constructor<LedgerState> constructor = LedgerState.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        LedgerState state = constructor.newInstance();
        state.setLastEntryIndex(0);
        state.setLastHash(LedgerService.GENESIS_HASH);

        when(states.findSingletonForUpdate()).thenReturn(Optional.of(state));
        when(entries.save(any(LedgerEntry.class))).thenAnswer(call -> {
            stored.add(call.getArgument(0));
            return call.getArgument(0);
        });
        when(entries.findAllOrderedWithTransaction()).thenReturn(stored);
        ledger = new LedgerService(entries, states);
    }

    @Test
    void emptyLedgerIsValid() {
        assertThat(ledger.verifyChain().valid()).isTrue();
    }

    @Test
    void entriesAreChainedToThePreviousHash() {
        LedgerEntry first = ledger.appendEntry(transaction());
        LedgerEntry second = ledger.appendEntry(transaction());

        assertThat(first.getPreviousHash()).isEqualTo(LedgerService.GENESIS_HASH);
        assertThat(second.getPreviousHash()).isEqualTo(first.getCurrentHash());
        assertThat(ledger.verifyChain().valid()).isTrue();
    }

    @Test
    void changingARecordedTransactionIsDetected() {
        Transaction tx = transaction();
        ledger.appendEntry(tx);

        tx.setStatus(TransactionStatus.REJECTED, Instant.now());

        assertThat(ledger.verifyChain().valid()).isFalse();
    }

    @Test
    void removingAnEntryIsDetected() {
        ledger.appendEntry(transaction());
        ledger.appendEntry(transaction());

        stored.remove(0);

        assertThat(ledger.verifyChain().valid()).isFalse();
    }

    private static Transaction transaction() {
        User user = new User(UUID.randomUUID(), "A", "a@test", "hash",
                new Role(UUID.randomUUID(), RoleName.CUSTOMER, "c"), Instant.now());
        return new Transaction(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "TX-1", null, null,
                TransactionType.DEPOSIT, BigDecimal.TEN, TransactionStatus.RECORDED, "test", 0, user, Instant.now());
    }
}
