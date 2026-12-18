package com.nexusbank.repository;

import com.nexusbank.domain.entity.LedgerEntry;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {
    @Query("SELECT l FROM LedgerEntry l JOIN FETCH l.transaction ORDER BY l.entryIndex ASC")
    List<LedgerEntry> findAllOrderedWithTransaction();

    Optional<LedgerEntry> findByTransactionId(UUID transactionId);
}