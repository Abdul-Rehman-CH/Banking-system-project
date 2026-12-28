package com.nexusbank.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexusbank.domain.entity.Account;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountTest {
    private final Account account =
            new Account(UUID.randomUUID(), null, "NX-T", "Test", new BigDecimal("100"), Instant.now());

    @Test
    void creditAndDebitChangeTheBalance() {
        account.credit(new BigDecimal("50"));
        account.debit(new BigDecimal("150"));

        assertThat(account.getBalance()).isEqualByComparingTo("0");
    }

    @Test
    void cannotGoNegative() {
        assertThatThrownBy(() -> account.debit(new BigDecimal("100.01"))).isInstanceOf(IllegalStateException.class);
        assertThat(account.getBalance()).isEqualByComparingTo("100");
    }
}
