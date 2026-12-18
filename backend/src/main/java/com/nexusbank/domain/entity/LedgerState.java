package com.nexusbank.domain.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "ledger_state")
public class LedgerState {
    @Id
    @Column(name = "id", nullable = false)
    private Integer id;

    @Column(name = "last_entry_index", nullable = false)
    private long lastEntryIndex;

    @Column(name = "last_hash", nullable = false, length = 64)
    private String lastHash;

    protected LedgerState() {}

    public Integer getId() { return id; }
    public long getLastEntryIndex() { return lastEntryIndex; }
    public void setLastEntryIndex(long lastEntryIndex) { this.lastEntryIndex = lastEntryIndex; }
    public String getLastHash() { return lastHash; }
    public void setLastHash(String lastHash) { this.lastHash = lastHash; }
}