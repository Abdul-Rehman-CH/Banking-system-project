package com.nexusbank.domain.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "kameti_contributions")
public class KametiContribution {
    @Id
    @Column(name = "contribution_id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "circle_id", nullable = false)
    private KametiCircle circle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private KametiMember member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false)
    private Transaction transaction;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "cycle_label", nullable = false, length = 64)
    private String cycleLabel;

    @Column(name = "paid_at", nullable = false, updatable = false)
    private Instant paidAt;

    protected KametiContribution() {}

    public KametiContribution(UUID id, KametiCircle circle, KametiMember member, Transaction transaction,
                              BigDecimal amount, String cycleLabel, Instant paidAt) {
        this.id = id;
        this.circle = circle;
        this.member = member;
        this.transaction = transaction;
        this.amount = amount;
        this.cycleLabel = cycleLabel;
        this.paidAt = paidAt;
    }

    public UUID getId() { return id; }
    public KametiCircle getCircle() { return circle; }
    public KametiMember getMember() { return member; }
    public Transaction getTransaction() { return transaction; }
    public BigDecimal getAmount() { return amount; }
    public String getCycleLabel() { return cycleLabel; }
    public Instant getPaidAt() { return paidAt; }
}