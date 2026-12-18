package com.nexusbank.controller;

import com.nexusbank.dto.BankingDtos.DashboardSummaryDto;
import com.nexusbank.security.SecurityUtils;
import com.nexusbank.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final DashboardService dashboardService;
    private final SecurityUtils securityUtils;

    public DashboardController(DashboardService dashboardService, SecurityUtils securityUtils) {
        this.dashboardService = dashboardService;
        this.securityUtils = securityUtils;
    }

    @GetMapping("/summary")
    public DashboardSummaryDto summary() {
        return dashboardService.getSummary(securityUtils.currentPrincipal());
    }
}