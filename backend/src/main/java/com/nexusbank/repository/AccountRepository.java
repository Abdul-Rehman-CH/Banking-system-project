package com.nexusbank.repository;

import com.nexusbank.domain.entity.Account;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, UUID> {
    List<Account> findByOwnerIdOrderByCreatedAtAsc(UUID ownerId);
    Optional<Account> findByAccountNumber(String accountNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Account a WHERE a.id = :id")
    Optional<Account> findByIdForUpdate(@Param("id") UUID id);

    /** IDs only, so no account is loaded into the session before it is row-locked. */
    @Query("SELECT a.id FROM Account a WHERE a.owner.id = :ownerId AND a.status = com.nexusbank.domain.enums.AccountStatus.ACTIVE ORDER BY a.createdAt ASC")
    List<UUID> findActiveIdsByOwner(@Param("ownerId") UUID ownerId);

    @Query("SELECT a FROM Account a JOIN FETCH a.owner ORDER BY a.createdAt ASC")
    List<Account> findAllWithOwner();
}