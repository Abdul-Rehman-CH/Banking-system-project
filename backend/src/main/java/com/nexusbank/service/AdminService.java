package com.nexusbank.service;

import com.nexusbank.domain.entity.RiskRule;
import com.nexusbank.domain.entity.Role;
import com.nexusbank.domain.entity.User;
import com.nexusbank.dto.AuthDtos.UserProfileDto;
import com.nexusbank.dto.BankingDtos.RiskRuleDto;
import com.nexusbank.dto.BankingDtos.UpdateRiskRuleRequest;
import com.nexusbank.dto.BankingDtos.UpdateUserStatusRequest;
import com.nexusbank.exception.NexusException;
import com.nexusbank.repository.RiskRuleRepository;
import com.nexusbank.repository.RoleRepository;
import com.nexusbank.repository.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {
    private final RiskRuleRepository riskRuleRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AuthService authService;

    public AdminService(
            RiskRuleRepository riskRuleRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            AuthService authService) {
        this.riskRuleRepository = riskRuleRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public List<RiskRuleDto> listRiskRules() {
        return riskRuleRepository.findAllByOrderByRuleCodeAsc().stream().map(this::toRuleDto).toList();
    }

    @Transactional
    public RiskRuleDto updateRiskRule(UUID ruleId, UpdateRiskRuleRequest req) {
        RiskRule rule = riskRuleRepository.findById(ruleId)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Risk rule not found"));
        rule.setEnabled(req.enabled());
        if (req.thresholdAmount() != null) {
            rule.setThresholdAmount(req.thresholdAmount());
        }
        if (req.velocityCount() != null) {
            rule.setVelocityCount(req.velocityCount());
        }
        if (req.velocityWindowMinutes() != null) {
            rule.setVelocityWindowMinutes(req.velocityWindowMinutes());
        }
        rule.setRiskPoints(req.riskPoints());
        rule.setUpdatedAt(Instant.now().truncatedTo(ChronoUnit.MILLIS));
        riskRuleRepository.save(rule);
        return toRuleDto(rule);
    }

    @Transactional(readOnly = true)
    public List<UserProfileDto> listUsers() {
        return userRepository.findAll().stream().map(authService::toProfile).toList();
    }

    @Transactional
    public UserProfileDto updateUser(UUID userId, UpdateUserStatusRequest req, UUID actorUserId) {
        if (userId.equals(actorUserId)) {
            throw new NexusException(HttpStatus.BAD_REQUEST, "Administrators cannot suspend or demote their own active account");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "User not found"));
        Role role = roleRepository.findByName(req.role())
                .orElseThrow(() -> new NexusException(HttpStatus.BAD_REQUEST, "Role not found"));
        user.setStatus(req.status());
        user.setRole(role);
        userRepository.save(user);
        return authService.toProfile(user);
    }

    private RiskRuleDto toRuleDto(RiskRule r) {
        return new RiskRuleDto(
                r.getId(),
                r.getRuleCode(),
                r.getName(),
                r.getDescription(),
                r.isEnabled(),
                r.getThresholdAmount(),
                r.getVelocityCount(),
                r.getVelocityWindowMinutes(),
                r.getRiskPoints(),
                r.getUpdatedAt()
        );
    }
}