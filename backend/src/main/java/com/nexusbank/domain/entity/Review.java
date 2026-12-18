package com.nexusbank.domain.entity;

import com.nexusbank.domain.enums.ReviewDecision;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reviews")
public class Review {
    @Id
    @Column(name = "review_id", nullable = false, updatable = false)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false, unique = true)
    private Transaction transaction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reviewer_id", nullable = false)
    private User reviewer;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, length = 24)
    private ReviewDecision decision;

    @Column(name = "notes", nullable = false, length = 1000)
    private String notes;

    @Column(name = "decided_at", nullable = false, updatable = false)
    private Instant decidedAt;

    protected Review() {}

    public Review(UUID id, Transaction transaction, User reviewer, ReviewDecision decision, String notes, Instant decidedAt) {
        this.id = id;
        this.transaction = transaction;
        this.reviewer = reviewer;
        this.decision = decision;
        this.notes = notes;
        this.decidedAt = decidedAt;
    }

    public UUID getId() { return id; }
    public Transaction getTransaction() { return transaction; }
    public User getReviewer() { return reviewer; }
    public ReviewDecision getDecision() { return decision; }
    public String getNotes() { return notes; }
    public Instant getDecidedAt() { return decidedAt; }
}