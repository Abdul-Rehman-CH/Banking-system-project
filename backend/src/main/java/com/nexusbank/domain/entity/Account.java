package com.nexusbank.domain.entity;

import com.nexusbank.domain.enums.AccountStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "accounts")
public class Account {
    @Id
    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(name = "account_number", nullable = false, unique = true, length = 32)
    private String accountNumber;

    @Column(name = "account_label", nullable = false, length = 80)
    private String accountLabel;

    @Column(name = "balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal balance = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "PKR";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private AccountStatus status = AccountStatus.ACTIVE;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Account() {}

    public Account(UUID id, User owner, String accountNumber, String accountLabel, BigDecimal initialBalance, Instant createdAt) {
        this.id = id;
        this.owner = owner;
        this.accountNumber = accountNumber;
        this.accountLabel = accountLabel;
        this.balance = initialBalance.setScale(4, RoundingMode.HALF_UP);
        this.currency = "PKR";
        this.status = AccountStatus.ACTIVE;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public User getOwner() { return owner; }
    public String getAccountNumber() { return accountNumber; }
    public String getAccountLabel() { return accountLabel; }
    public BigDecimal getBalance() { return balance; }
    public void credit(BigDecimal amount) {
        this.balance = this.balance.add(amount).setScale(4, RoundingMode.HALF_UP);
    }
    public void debit(BigDecimal amount) {
        BigDecimal next = this.balance.subtract(amount).setScale(4, RoundingMode.HALF_UP);
        if (next.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Insufficient account balance");
        }
        this.balance = next;
    }
    public String getCurrency() { return currency; }
    public AccountStatus getStatus() { return status; }
    public void setStatus(AccountStatus status) { this.status = status; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
}