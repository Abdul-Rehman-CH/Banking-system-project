package com.nexusbank.repository;

import com.nexusbank.domain.entity.KametiMember;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KametiMemberRepository extends JpaRepository<KametiMember, UUID> {
    /** Memberships that count towards the 8-group limit and the auto-pay threshold. */
    @Query("SELECT m FROM KametiMember m JOIN FETCH m.circle c WHERE m.user.id = :userId AND c.status <> 'COMPLETED' ORDER BY c.createdAt ASC")
    List<KametiMember> findOpenByUserId(@Param("userId") UUID userId);

    @Query("SELECT m FROM KametiMember m JOIN FETCH m.circle c WHERE m.user.id = :userId ORDER BY c.createdAt ASC")
    List<KametiMember> findAllByUserId(@Param("userId") UUID userId);

    List<KametiMember> findByCircleIdOrderByPayoutOrderAsc(UUID circleId);
    Optional<KametiMember> findByCircleIdAndUserId(UUID circleId, UUID userId);
}