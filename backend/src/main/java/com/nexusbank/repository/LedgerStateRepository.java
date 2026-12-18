package com.nexusbank.repository;

import com.nexusbank.domain.entity.LedgerState;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface LedgerStateRepository extends JpaRepository<LedgerState, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ls FROM LedgerState ls WHERE ls.id = 1")
    Optional<LedgerState> findSingletonForUpdate();
}