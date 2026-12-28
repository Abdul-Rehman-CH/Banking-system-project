package com.nexusbank.domain.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "kameti_circles")
public class KametiCircle {
    @Id
    @Column(name = "circle_id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "circle_code", nullable = false, unique = true, length = 32)
    private String circleCode;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "target_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal targetAmount;

    @Column(name = "monthly_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal monthlyAmount;

    @Column(name = "total_members", nullable = false)
    private int totalMembers;

    @Column(name = "collected_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal collectedAmount;

    @Column(name = "current_cycle_label", nullable = false, length = 64)
    private String currentCycleLabel;

    @Column(name = "next_due_date", nullable = false)
    private LocalDate nextDueDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pool_account_id", nullable = false)
    private Account poolAccount;

    /** Null for the seeded demo circle. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creator_id")
    private User creator;

    @Column(name = "current_cycle", nullable = false)
    private int currentCycle = 1;

    /** FORMING (waiting for members), ACTIVE or COMPLETED. */
    @Column(name = "status", nullable = false, length = 24)
    private String status = "ACTIVE";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected KametiCircle() {}

    public KametiCircle(UUID id, String circleCode, String name, BigDecimal targetAmount, BigDecimal monthlyAmount,
                        int totalMembers, BigDecimal collectedAmount, String currentCycleLabel,
                        LocalDate nextDueDate, Account poolAccount, Instant createdAt) {
        this.id = id;
        this.circleCode = circleCode;
        this.name = name;
        this.targetAmount = targetAmount.setScale(4, RoundingMode.HALF_UP);
        this.monthlyAmount = monthlyAmount.setScale(4, RoundingMode.HALF_UP);
        this.totalMembers = totalMembers;
        this.collectedAmount = collectedAmount.setScale(4, RoundingMode.HALF_UP);
        this.currentCycleLabel = currentCycleLabel;
        this.nextDueDate = nextDueDate;
        this.poolAccount = poolAccount;
        this.createdAt = createdAt;
    }

    /** A new user-created group, which stays FORMING until every seat is taken. */
    public static KametiCircle forming(UUID id, String circleCode, String name, BigDecimal monthlyAmount,
                                       int totalMembers, Account poolAccount, User creator, Instant createdAt) {
        KametiCircle circle = new KametiCircle(id, circleCode, name,
                monthlyAmount.multiply(BigDecimal.valueOf(totalMembers)), monthlyAmount, totalMembers,
                BigDecimal.ZERO, "Waiting for members", LocalDate.now(), poolAccount, createdAt);
        circle.creator = creator;
        circle.status = "FORMING";
        return circle;
    }

    public void openCycle(int cycle, LocalDate dueDate, String label) {
        this.status = "ACTIVE";
        this.currentCycle = cycle;
        this.nextDueDate = dueDate;
        this.currentCycleLabel = label;
        this.collectedAmount = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
    }

    public void complete() {
        this.status = "COMPLETED";
        this.currentCycleLabel = "Completed";
    }

    public User getCreator() { return creator; }
    public int getCurrentCycle() { return currentCycle; }
    public UUID getId() { return id; }
    public String getCircleCode() { return circleCode; }
    public String getName() { return name; }
    public BigDecimal getTargetAmount() { return targetAmount; }
    public BigDecimal getMonthlyAmount() { return monthlyAmount; }
    public int getTotalMembers() { return totalMembers; }
    public BigDecimal getCollectedAmount() { return collectedAmount; }
    public void addCollected(BigDecimal amount) {
        this.collectedAmount = this.collectedAmount.add(amount).setScale(4, RoundingMode.HALF_UP);
    }
    public String getCurrentCycleLabel() { return currentCycleLabel; }
    public LocalDate getNextDueDate() { return nextDueDate; }
    public Account getPoolAccount() { return poolAccount; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}