package com.nexusbank.service;

import com.nexusbank.domain.entity.Account;
import com.nexusbank.domain.enums.RoleName;
import com.nexusbank.domain.enums.TransactionStatus;
import com.nexusbank.dto.BankingDtos.DashboardSummaryDto;
import com.nexusbank.dto.BankingDtos.KametiCircleDto;
import com.nexusbank.repository.AccountRepository;
import com.nexusbank.repository.LedgerEntryRepository;
import com.nexusbank.repository.TransactionRepository;
import com.nexusbank.security.NexusUserDetails;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final LedgerService ledgerService;
    private final KametiService kametiService;

    public DashboardService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            LedgerEntryRepository ledgerEntryRepository,
            LedgerService ledgerService,
            KametiService kametiService) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.ledgerService = ledgerService;
        this.kametiService = kametiService;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryDto getSummary(NexusUserDetails principal) {
        List<Account> accounts = (principal.getRole() == RoleName.CUSTOMER)
                ? accountRepository.findByOwnerIdOrderByCreatedAtAsc(principal.getUserId())
                : accountRepository.findAllWithOwner();

        BigDecimal totalBalance = accounts.stream()
                .map(Account::getBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Account primary = accounts.isEmpty() ? null : accounts.get(0);

        long txCount = (principal.getRole() == RoleName.CUSTOMER)
                ? transactionRepository.findAllForUser(principal.getUserId()).size()
                : transactionRepository.count();

        long heldCount = transactionRepository.countByStatus(TransactionStatus.HELD);
        long ledgerCount = ledgerEntryRepository.count();
        boolean ledgerHealthy = ledgerService.verifyChain().valid();
        KametiCircleDto kameti = kametiService.getPrimaryCircle(principal.getUserId());

        return new DashboardSummaryDto(
                totalBalance,
                primary != null ? primary.getAccountNumber() : "N/A",
                primary != null ? primary.getId() : null,
                txCount,
                heldCount,
                ledgerCount,
                ledgerHealthy,
                kameti
        );
    }
}