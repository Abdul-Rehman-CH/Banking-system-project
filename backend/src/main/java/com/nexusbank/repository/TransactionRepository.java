package com.nexusbank.repository;

import com.nexusbank.domain.entity.Transaction;
import com.nexusbank.domain.enums.TransactionStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {
    Optional<Transaction> findByRequestId(UUID requestId);
    Optional<Transaction> findByTraceId(UUID traceId);
    Optional<Transaction> findByTxCodeIgnoreCase(String txCode);

    List<Transaction> findByStatusOrderByCreatedAtDesc(TransactionStatus status);
    long countByStatus(TransactionStatus status);

    @Query("""
        SELECT t FROM Transaction t
        LEFT JOIN FETCH t.senderAccount s LEFT JOIN FETCH s.owner
        LEFT JOIN FETCH t.receiverAccount r LEFT JOIN FETCH r.owner
        WHERE (s.owner.id = :userId OR r.owner.id = :userId)
        ORDER BY t.createdAt DESC
    """)
    List<Transaction> findAllForUser(@Param("userId") UUID userId);

    @Query("""
        SELECT t FROM Transaction t
        LEFT JOIN FETCH t.senderAccount s LEFT JOIN FETCH s.owner
        LEFT JOIN FETCH t.receiverAccount r LEFT JOIN FETCH r.owner
        ORDER BY t.createdAt DESC
    """)
    List<Transaction> findAllWithAccounts();

    @Query("""
        SELECT COUNT(t) FROM Transaction t
        WHERE t.senderAccount.id = :senderAccountId
          AND t.createdAt >= :since
    """)
    long countRecentBySender(@Param("senderAccountId") UUID senderAccountId, @Param("since") Instant since);

    @Query("""
        SELECT COUNT(t) > 0 FROM Transaction t
        WHERE t.senderAccount.id = :senderAccountId
          AND t.receiverAccount.id = :receiverAccountId
          AND t.status = com.nexusbank.domain.enums.TransactionStatus.RECORDED
    """)
    boolean existsPriorCompletedTransfer(@Param("senderAccountId") UUID senderAccountId,
                                         @Param("receiverAccountId") UUID receiverAccountId);
}