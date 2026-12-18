package com.nexusbank.repository;

import com.nexusbank.domain.entity.KametiContribution;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KametiContributionRepository extends JpaRepository<KametiContribution, UUID> {
    List<KametiContribution> findByCircleIdOrderByPaidAtDesc(UUID circleId);
}