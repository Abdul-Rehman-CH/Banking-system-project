package com.nexusbank.controller;

import com.nexusbank.dto.BankingDtos.TraceResponse;
import com.nexusbank.security.SecurityUtils;
import com.nexusbank.service.TraceService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/traces")
public class TraceController {
    private final TraceService traceService;
    private final SecurityUtils securityUtils;

    public TraceController(TraceService traceService, SecurityUtils securityUtils) {
        this.traceService = traceService;
        this.securityUtils = securityUtils;
    }

    @GetMapping("/{identifier}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'REVIEWER', 'ADMIN', 'AUDITOR')")
    public TraceResponse inspect(@PathVariable String identifier) {
        return traceService.findTrace(identifier, securityUtils.currentPrincipal());
    }
}