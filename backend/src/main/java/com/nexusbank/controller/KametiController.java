package com.nexusbank.controller;

import com.nexusbank.dto.BankingDtos.KametiCircleDto;
import com.nexusbank.dto.BankingDtos.KametiContributeRequest;
import com.nexusbank.security.SecurityUtils;
import com.nexusbank.service.KametiService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/kameti")
public class KametiController {
    private final KametiService kametiService;
    private final SecurityUtils securityUtils;

    public KametiController(KametiService kametiService, SecurityUtils securityUtils) {
        this.kametiService = kametiService;
        this.securityUtils = securityUtils;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN', 'AUDITOR')")
    public KametiCircleDto getCircle() {
        return kametiService.getPrimaryCircle(securityUtils.currentPrincipal().getUserId());
    }

    @PostMapping("/{circleId}/contribute")
    @PreAuthorize("hasRole('CUSTOMER')")
    public KametiCircleDto contribute(
            @PathVariable UUID circleId,
            @Valid @RequestBody KametiContributeRequest request) {
        return kametiService.contribute(circleId, request, securityUtils.currentPrincipal());
    }
}