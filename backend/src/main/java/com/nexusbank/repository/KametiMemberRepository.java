package com.nexusbank.repository;

import com.nexusbank.domain.entity.KametiMember;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KametiMemberRepository extends JpaRepository<KametiMember, UUID> {
    List<KametiMember> findByCircleIdOrderByPayoutOrderAsc(UUID circleId);
    Optional<KametiMember> findByCircleIdAndUserId(UUID circleId, UUID userId);
}