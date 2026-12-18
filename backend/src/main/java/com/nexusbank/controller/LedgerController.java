package com.nexusbank.controller;

import com.nexusbank.dto.BankingDtos.LedgerEntryDto;
import com.nexusbank.dto.BankingDtos.LedgerVerificationResponse;
import com.nexusbank.service.LedgerService;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ledger")
public class LedgerController {
    private final LedgerService ledgerService;

    public LedgerController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @GetMapping("/entries")
    @PreAuthorize("hasAnyRole('ADMIN', 'AUDITOR')")
    public List<LedgerEntryDto> entries() {
        return ledgerService.listEntries();
    }

    @GetMapping("/verify")
    @PreAuthorize("hasAnyRole('ADMIN', 'AUDITOR')")
    public LedgerVerificationResponse verify() {
        return ledgerService.verifyChain();
    }
}