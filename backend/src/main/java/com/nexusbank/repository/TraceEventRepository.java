package com.nexusbank.repository;

import com.nexusbank.domain.entity.TraceEvent;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TraceEventRepository extends JpaRepository<TraceEvent, UUID> {
    List<TraceEvent> findByTransactionIdOrderBySequenceNoAsc(UUID transactionId);
    int countByTransactionId(UUID transactionId);
}