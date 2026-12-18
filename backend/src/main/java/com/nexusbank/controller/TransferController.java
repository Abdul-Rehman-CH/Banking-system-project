package com.nexusbank.controller;

import com.nexusbank.dto.BankingDtos.TransactionDto;
import com.nexusbank.dto.BankingDtos.TransferRequest;
import com.nexusbank.security.SecurityUtils;
import com.nexusbank.service.TransferService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {
    private final TransferService transferService;
    private final SecurityUtils securityUtils;

    public TransferController(TransferService transferService, SecurityUtils securityUtils) {
        this.transferService = transferService;
        this.securityUtils = securityUtils;
    }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public TransactionDto submitTransfer(@Valid @RequestBody TransferRequest request) {
        return transferService.submitTransfer(request, securityUtils.currentPrincipal());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('CUSTOMER', 'REVIEWER', 'ADMIN', 'AUDITOR')")
    public List<TransactionDto> listTransactions() {
        return transferService.listTransactions(securityUtils.currentPrincipal());
    }
}