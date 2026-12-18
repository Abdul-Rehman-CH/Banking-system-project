package com.nexusbank.repository;

import com.nexusbank.domain.entity.RiskFlag;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskFlagRepository extends JpaRepository<RiskFlag, UUID> {
    List<RiskFlag> findByTransactionIdOrderByCreatedAtAsc(UUID transactionId);
}