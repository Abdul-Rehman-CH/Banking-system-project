package com.nexusbank.controller;

import com.nexusbank.dto.BankingDtos.*;
import com.nexusbank.security.SecurityUtils;
import com.nexusbank.service.AccountService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {
    private final AccountService accountService;
    private final SecurityUtils securityUtils;

    public AccountController(AccountService accountService, SecurityUtils securityUtils) {
        this.accountService = accountService;
        this.securityUtils = securityUtils;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN', 'AUDITOR')")
    public List<AccountDto> listAccounts() {
        return accountService.listVisibleAccounts(securityUtils.currentPrincipal());
    }

    @GetMapping("/recipients")
    @PreAuthorize("hasRole('CUSTOMER')")
    public List<RecipientDirectoryDto> listRecipients() {
        return accountService.listRecipients(securityUtils.currentPrincipal());
    }

    @PostMapping("/{accountId}/deposit")
    @PreAuthorize("hasRole('CUSTOMER')")
    public TransactionDto deposit(@PathVariable UUID accountId, @Valid @RequestBody DepositWithdrawRequest request) {
        return accountService.deposit(accountId, request, securityUtils.currentPrincipal());
    }

    @PostMapping("/{accountId}/withdraw")
    @PreAuthorize("hasRole('CUSTOMER')")
    public TransactionDto withdraw(@PathVariable UUID accountId, @Valid @RequestBody DepositWithdrawRequest request) {
        return accountService.withdraw(accountId, request, securityUtils.currentPrincipal());
    }
}