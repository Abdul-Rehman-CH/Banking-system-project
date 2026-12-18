package com.nexusbank.domain.entity;

import com.nexusbank.domain.enums.TraceEventType;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trace_events")
public class TraceEvent {
    @Id
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false)
    private Transaction transaction;

    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 64)
    private TraceEventType eventType;

    @Column(name = "actor_email", nullable = false, length = 160)
    private String actorEmail;

    @Column(name = "actor_role", nullable = false, length = 32)
    private String actorRole;

    @Column(name = "details_json", nullable = false, columnDefinition = "TEXT")
    private String detailsJson;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected TraceEvent() {}

    public TraceEvent(UUID id, Transaction transaction, int sequenceNo, TraceEventType eventType,
                      String actorEmail, String actorRole, String detailsJson, Instant occurredAt) {
        this.id = id;
        this.transaction = transaction;
        this.sequenceNo = sequenceNo;
        this.eventType = eventType;
        this.actorEmail = actorEmail;
        this.actorRole = actorRole;
        this.detailsJson = detailsJson;
        this.occurredAt = occurredAt;
    }

    public UUID getId() { return id; }
    public Transaction getTransaction() { return transaction; }
    public int getSequenceNo() { return sequenceNo; }
    public TraceEventType getEventType() { return eventType; }
    public String getActorEmail() { return actorEmail; }
    public String getActorRole() { return actorRole; }
    public String getDetailsJson() { return detailsJson; }
    public Instant getOccurredAt() { return occurredAt; }
}