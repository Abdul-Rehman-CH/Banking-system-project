package com.nexusbank.repository;

import com.nexusbank.domain.entity.KametiCircle;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KametiCircleRepository extends JpaRepository<KametiCircle, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM KametiCircle c WHERE c.id = :id")
    Optional<KametiCircle> findByIdForUpdate(@Param("id") UUID id);

    boolean existsByCreatorId(UUID creatorId);
    List<KametiCircle> findByStatusOrderByCreatedAtAsc(String status);

    Optional<KametiCircle> findByCircleCode(String circleCode);
    List<KametiCircle> findAllByOrderByCreatedAtAsc();
}