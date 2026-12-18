package com.nexusbank.controller;

import com.nexusbank.dto.BankingDtos.ReviewDecisionRequest;
import com.nexusbank.dto.BankingDtos.TransactionDto;
import com.nexusbank.security.SecurityUtils;
import com.nexusbank.service.ReviewService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reviews")
public class RiskReviewController {
    private final ReviewService reviewService;
    private final SecurityUtils securityUtils;

    public RiskReviewController(ReviewService reviewService, SecurityUtils securityUtils) {
        this.reviewService = reviewService;
        this.securityUtils = securityUtils;
    }

    @GetMapping("/queue")
    @PreAuthorize("hasAnyRole('REVIEWER', 'ADMIN', 'AUDITOR')")
    public List<TransactionDto> queue() {
        return reviewService.getHeldQueue();
    }

    @PostMapping("/{transactionId}")
    @PreAuthorize("hasRole('REVIEWER')")
    public TransactionDto decide(
            @PathVariable UUID transactionId,
            @Valid @RequestBody ReviewDecisionRequest request) {
        return reviewService.decide(transactionId, request, securityUtils.currentPrincipal());
    }
}