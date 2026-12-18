package com.nexusbank.domain.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "risk_rules")
public class RiskRule {
    @Id
    @Column(name = "rule_id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "rule_code", nullable = false, unique = true, length = 64)
    private String ruleCode;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "description", nullable = false, length = 400)
    private String description;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "threshold_amount", precision = 19, scale = 4)
    private BigDecimal thresholdAmount;

    @Column(name = "velocity_count")
    private Integer velocityCount;

    @Column(name = "velocity_window_minutes")
    private Integer velocityWindowMinutes;

    @Column(name = "risk_points", nullable = false)
    private int riskPoints;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected RiskRule() {}

    public RiskRule(UUID id, String ruleCode, String name, String description, boolean enabled,
                    BigDecimal thresholdAmount, Integer velocityCount, Integer velocityWindowMinutes,
                    int riskPoints, Instant updatedAt) {
        this.id = id;
        this.ruleCode = ruleCode;
        this.name = name;
        this.description = description;
        this.enabled = enabled;
        this.thresholdAmount = thresholdAmount;
        this.velocityCount = velocityCount;
        this.velocityWindowMinutes = velocityWindowMinutes;
        this.riskPoints = riskPoints;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public String getRuleCode() { return ruleCode; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public BigDecimal getThresholdAmount() { return thresholdAmount; }
    public void setThresholdAmount(BigDecimal thresholdAmount) { this.thresholdAmount = thresholdAmount; }
    public Integer getVelocityCount() { return velocityCount; }
    public void setVelocityCount(Integer velocityCount) { this.velocityCount = velocityCount; }
    public Integer getVelocityWindowMinutes() { return velocityWindowMinutes; }
    public void setVelocityWindowMinutes(Integer velocityWindowMinutes) { this.velocityWindowMinutes = velocityWindowMinutes; }
    public int getRiskPoints() { return riskPoints; }
    public void setRiskPoints(int riskPoints) { this.riskPoints = riskPoints; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}