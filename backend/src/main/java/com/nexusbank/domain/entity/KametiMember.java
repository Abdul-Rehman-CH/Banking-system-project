package com.nexusbank.domain.entity;

import com.nexusbank.domain.enums.ContributionStatus;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "kameti_members")
public class KametiMember {
    @Id
    @Column(name = "member_id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "circle_id", nullable = false)
    private KametiCircle circle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "initials", nullable = false, length = 8)
    private String initials;

    @Column(name = "payout_order", nullable = false)
    private int payoutOrder;

    @Column(name = "payout_month_label", nullable = false, length = 64)
    private String payoutMonthLabel;

    @Enumerated(EnumType.STRING)
    @Column(name = "contribution_status", nullable = false, length = 24)
    private ContributionStatus contributionStatus;

    @Column(name = "next_payout", nullable = false)
    private boolean nextPayout;

    protected KametiMember() {}

    public KametiMember(UUID id, KametiCircle circle, User user, String displayName, String initials,
                        int payoutOrder, String payoutMonthLabel, ContributionStatus contributionStatus, boolean nextPayout) {
        this.id = id;
        this.circle = circle;
        this.user = user;
        this.displayName = displayName;
        this.initials = initials;
        this.payoutOrder = payoutOrder;
        this.payoutMonthLabel = payoutMonthLabel;
        this.contributionStatus = contributionStatus;
        this.nextPayout = nextPayout;
    }

    public UUID getId() { return id; }
    public KametiCircle getCircle() { return circle; }
    public User getUser() { return user; }
    public String getDisplayName() { return displayName; }
    public String getInitials() { return initials; }
    public int getPayoutOrder() { return payoutOrder; }
    public String getPayoutMonthLabel() { return payoutMonthLabel; }
    public ContributionStatus getContributionStatus() { return contributionStatus; }
    public void setContributionStatus(ContributionStatus contributionStatus) { this.contributionStatus = contributionStatus; }
    public boolean isNextPayout() { return nextPayout; }
    public void setNextPayout(boolean nextPayout) { this.nextPayout = nextPayout; }
    public void setPayoutMonthLabel(String payoutMonthLabel) { this.payoutMonthLabel = payoutMonthLabel; }
}