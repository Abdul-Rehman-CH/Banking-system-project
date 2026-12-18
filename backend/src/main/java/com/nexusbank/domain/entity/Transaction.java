package com.nexusbank.domain.entity;

import com.nexusbank.domain.enums.TransactionStatus;
import com.nexusbank.domain.enums.TransactionType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transactions")
public class Transaction {
    @Id
    @Column(name = "transaction_id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "request_id", nullable = false, unique = true, updatable = false)
    private UUID requestId;

    @Column(name = "trace_id", nullable = false, unique = true, updatable = false)
    private UUID traceId;

    @Column(name = "tx_code", nullable = false, unique = true, updatable = false, length = 32)
    private String txCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_account_id")
    private Account senderAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receiver_account_id")
    private Account receiverAccount;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 32)
    private TransactionType transactionType;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "PKR";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private TransactionStatus status;

    @Column(name = "note", length = 255)
    private String note;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Transaction() {}

    public Transaction(UUID id, UUID requestId, UUID traceId, String txCode, Account senderAccount,
                       Account receiverAccount, TransactionType transactionType, BigDecimal amount,
                       TransactionStatus status, String note, int riskScore, User createdBy, Instant now) {
        this.id = id;
        this.requestId = requestId;
        this.traceId = traceId;
        this.txCode = txCode;
        this.senderAccount = senderAccount;
        this.receiverAccount = receiverAccount;
        this.transactionType = transactionType;
        this.amount = amount.setScale(4, RoundingMode.HALF_UP);
        this.currency = "PKR";
        this.status = status;
        this.note = note;
        this.riskScore = riskScore;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getRequestId() { return requestId; }
    public UUID getTraceId() { return traceId; }
    public String getTxCode() { return txCode; }
    public Account getSenderAccount() { return senderAccount; }
    public Account getReceiverAccount() { return receiverAccount; }
    public TransactionType getTransactionType() { return transactionType; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public TransactionStatus getStatus() { return status; }
    public void setStatus(TransactionStatus status, Instant updatedAt) {
        this.status = status;
        this.updatedAt = updatedAt;
    }
    public String getNote() { return note; }
    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }
    public User getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}