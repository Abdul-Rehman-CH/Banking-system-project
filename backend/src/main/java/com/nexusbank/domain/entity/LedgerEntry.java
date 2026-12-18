package com.nexusbank.domain.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {
    @Id
    @Column(name = "entry_id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "entry_index", nullable = false, unique = true, updatable = false)
    private long entryIndex;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false, unique = true, updatable = false)
    private Transaction transaction;

    @Column(name = "canonical_payload", nullable = false, columnDefinition = "TEXT")
    private String canonicalPayload;

    @Column(name = "previous_hash", nullable = false, length = 64, updatable = false)
    private String previousHash;

    @Column(name = "current_hash", nullable = false, length = 64, updatable = false)
    private String currentHash;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    protected LedgerEntry() {}

    public LedgerEntry(UUID id, long entryIndex, Transaction transaction, String canonicalPayload,
                       String previousHash, String currentHash, Instant recordedAt) {
        this.id = id;
        this.entryIndex = entryIndex;
        this.transaction = transaction;
        this.canonicalPayload = canonicalPayload;
        this.previousHash = previousHash;
        this.currentHash = currentHash;
        this.recordedAt = recordedAt;
    }

    public UUID getId() { return id; }
    public long getEntryIndex() { return entryIndex; }
    public Transaction getTransaction() { return transaction; }
    public String getCanonicalPayload() { return canonicalPayload; }
    public String getPreviousHash() { return previousHash; }
    public String getCurrentHash() { return currentHash; }
    public Instant getRecordedAt() { return recordedAt; }
}