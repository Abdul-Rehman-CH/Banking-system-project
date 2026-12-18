package com.nexusbank.controller;

import com.nexusbank.dto.AuthDtos.UserProfileDto;
import com.nexusbank.dto.BankingDtos.RiskRuleDto;
import com.nexusbank.dto.BankingDtos.UpdateRiskRuleRequest;
import com.nexusbank.dto.BankingDtos.UpdateUserStatusRequest;
import com.nexusbank.security.SecurityUtils;
import com.nexusbank.service.AdminService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService adminService;
    private final SecurityUtils securityUtils;

    public AdminController(AdminService adminService, SecurityUtils securityUtils) {
        this.adminService = adminService;
        this.securityUtils = securityUtils;
    }

    @GetMapping("/risk-rules")
    @PreAuthorize("hasAnyRole('ADMIN', 'REVIEWER', 'AUDITOR')")
    public List<RiskRuleDto> listRiskRules() {
        return adminService.listRiskRules();
    }

    @PutMapping("/risk-rules/{ruleId}")
    @PreAuthorize("hasRole('ADMIN')")
    public RiskRuleDto updateRiskRule(@PathVariable UUID ruleId, @Valid @RequestBody UpdateRiskRuleRequest request) {
        return adminService.updateRiskRule(ruleId, request);
    }

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserProfileDto> listUsers() {
        return adminService.listUsers();
    }

    @PatchMapping("/users/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserProfileDto updateUser(@PathVariable UUID userId, @Valid @RequestBody UpdateUserStatusRequest request) {
        return adminService.updateUser(userId, request, securityUtils.currentPrincipal().getUserId());
    }
}