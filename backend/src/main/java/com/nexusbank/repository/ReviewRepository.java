package com.nexusbank.repository;

import com.nexusbank.domain.entity.Review;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewRepository extends JpaRepository<Review, UUID> {
    Optional<Review> findByTransactionId(UUID transactionId);
}