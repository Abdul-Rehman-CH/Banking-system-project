package com.nexusbank.domain.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "risk_flags")
public class RiskFlag {
    @Id
    @Column(name = "flag_id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false)
    private Transaction transaction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rule_id", nullable = false)
    private RiskRule rule;

    @Column(name = "rule_code", nullable = false, length = 64)
    private String ruleCode;

    @Column(name = "score_impact", nullable = false)
    private int scoreImpact;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RiskFlag() {}

    public RiskFlag(UUID id, Transaction transaction, RiskRule rule, String ruleCode, int scoreImpact, String reason, Instant createdAt) {
        this.id = id;
        this.transaction = transaction;
        this.rule = rule;
        this.ruleCode = ruleCode;
        this.scoreImpact = scoreImpact;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public Transaction getTransaction() { return transaction; }
    public RiskRule getRule() { return rule; }
    public String getRuleCode() { return ruleCode; }
    public int getScoreImpact() { return scoreImpact; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
}