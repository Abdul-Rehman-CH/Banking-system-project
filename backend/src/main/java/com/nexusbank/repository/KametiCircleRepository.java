package com.nexusbank.repository;

import com.nexusbank.domain.entity.KametiCircle;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KametiCircleRepository extends JpaRepository<KametiCircle, UUID> {
    Optional<KametiCircle> findByCircleCode(String circleCode);
    List<KametiCircle> findAllByOrderByCreatedAtAsc();
}