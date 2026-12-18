package com.nexusbank.repository;

import com.nexusbank.domain.entity.RiskRule;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskRuleRepository extends JpaRepository<RiskRule, UUID> {
    Optional<RiskRule> findByRuleCode(String ruleCode);
    List<RiskRule> findAllByOrderByRuleCodeAsc();
}