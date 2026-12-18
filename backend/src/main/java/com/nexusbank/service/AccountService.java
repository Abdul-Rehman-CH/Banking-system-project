package com.nexusbank.service;

import com.nexusbank.domain.entity.Account;
import com.nexusbank.domain.entity.Transaction;
import com.nexusbank.domain.entity.User;
import com.nexusbank.domain.enums.*;
import com.nexusbank.dto.BankingDtos.*;
import com.nexusbank.exception.NexusException;
import com.nexusbank.repository.AccountRepository;
import com.nexusbank.repository.TransactionRepository;
import com.nexusbank.repository.UserRepository;
import com.nexusbank.security.NexusUserDetails;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final TraceService traceService;
    private final LedgerService ledgerService;
    private final NotificationAdapter notificationAdapter;

    public AccountService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            UserRepository userRepository,
            TraceService traceService,
            LedgerService ledgerService,
            NotificationAdapter notificationAdapter) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.traceService = traceService;
        this.ledgerService = ledgerService;
        this.notificationAdapter = notificationAdapter;
    }

    @Transactional(readOnly = true)
    public List<AccountDto> listVisibleAccounts(NexusUserDetails principal) {
        List<Account> accounts = (principal.getRole() == RoleName.ADMIN || principal.getRole() == RoleName.AUDITOR)
                ? accountRepository.findAllWithOwner()
                : accountRepository.findByOwnerIdOrderByCreatedAtAsc(principal.getUserId());
        return accounts.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<RecipientDirectoryDto> listRecipients(NexusUserDetails principal) {
        return accountRepository.findAllWithOwner().stream()
                .filter(a -> a.getStatus() == AccountStatus.ACTIVE)
                .filter(a -> !a.getOwner().getId().equals(principal.getUserId()))
                .filter(a -> a.getOwner().getRole().getName() == RoleName.CUSTOMER)
                .map(a -> new RecipientDirectoryDto(
                        a.getId(),
                        a.getAccountNumber(),
                        a.getAccountLabel(),
                        a.getOwner().getFullName()
                ))
                .toList();
    }

    @Transactional
    public TransactionDto deposit(UUID accountId, DepositWithdrawRequest req, NexusUserDetails principal) {
        Optional<Transaction> existing = transactionRepository.findByRequestId(req.requestId());
        if (existing.isPresent()) {
            return traceService.toTransactionDto(existing.get(), true);
        }

        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Account not found"));
        enforceOwner(account, principal);
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new NexusException(HttpStatus.BAD_REQUEST, "Account is not active");
        }

        User actor = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new NexusException(HttpStatus.UNAUTHORIZED, "User not found"));
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        account.credit(req.amount());
        accountRepository.save(account);

        Transaction tx = new Transaction(
                UUID.randomUUID(),
                req.requestId(),
                UUID.randomUUID(),
                generateTxCode(),
                null,
                account,
                TransactionType.DEPOSIT,
                req.amount(),
                TransactionStatus.RECORDED,
                sanitizeNote(req.note(), "Simulated deposit"),
                0,
                actor,
                now
        );
        transactionRepository.save(tx);

        traceService.recordEvent(tx, TraceEventType.REQUEST_RECEIVED, actor.getEmail(), principal.getRole().name(),
                Map.of("type", "DEPOSIT", "amount", req.amount(), "account", account.getAccountNumber()));
        traceService.recordEvent(tx, TraceEventType.REQUEST_VALIDATED, actor.getEmail(), principal.getRole().name(),
                Map.of("status", "ACTIVE", "newBalance", account.getBalance()));
        ledgerService.appendEntry(tx);
        traceService.recordEvent(tx, TraceEventType.LEDGER_RECORDED, "ledger-service@nexusbank.internal", "SYSTEM",
                Map.of("txCode", tx.getTxCode()));
        notificationAdapter.notifyStatus(tx, "Deposit of PKR " + req.amount() + " recorded.");

        return traceService.toTransactionDto(tx, false);
    }

    @Transactional
    public TransactionDto withdraw(UUID accountId, DepositWithdrawRequest req, NexusUserDetails principal) {
        Optional<Transaction> existing = transactionRepository.findByRequestId(req.requestId());
        if (existing.isPresent()) {
            return traceService.toTransactionDto(existing.get(), true);
        }

        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Account not found"));
        enforceOwner(account, principal);
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new NexusException(HttpStatus.BAD_REQUEST, "Account is not active");
        }
        if (account.getBalance().compareTo(req.amount()) < 0) {
            throw new NexusException(HttpStatus.BAD_REQUEST, "Insufficient balance for withdrawal");
        }

        User actor = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new NexusException(HttpStatus.UNAUTHORIZED, "User not found"));
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        account.debit(req.amount());
        accountRepository.save(account);

        Transaction tx = new Transaction(
                UUID.randomUUID(),
                req.requestId(),
                UUID.randomUUID(),
                generateTxCode(),
                account,
                null,
                TransactionType.WITHDRAWAL,
                req.amount(),
                TransactionStatus.RECORDED,
                sanitizeNote(req.note(), "Simulated withdrawal"),
                0,
                actor,
                now
        );
        transactionRepository.save(tx);

        traceService.recordEvent(tx, TraceEventType.REQUEST_RECEIVED, actor.getEmail(), principal.getRole().name(),
                Map.of("type", "WITHDRAWAL", "amount", req.amount(), "account", account.getAccountNumber()));
        traceService.recordEvent(tx, TraceEventType.REQUEST_VALIDATED, actor.getEmail(), principal.getRole().name(),
                Map.of("status", "ACTIVE", "newBalance", account.getBalance()));
        ledgerService.appendEntry(tx);
        traceService.recordEvent(tx, TraceEventType.LEDGER_RECORDED, "ledger-service@nexusbank.internal", "SYSTEM",
                Map.of("txCode", tx.getTxCode()));
        notificationAdapter.notifyStatus(tx, "Withdrawal of PKR " + req.amount() + " recorded.");

        return traceService.toTransactionDto(tx, false);
    }

    public AccountDto toDto(Account a) {
        return new AccountDto(
                a.getId(),
                a.getAccountNumber(),
                a.getAccountLabel(),
                a.getBalance(),
                a.getCurrency(),
                a.getStatus(),
                a.getVersion(),
                a.getOwner().getFullName(),
                a.getOwner().getEmail()
        );
    }

    private void enforceOwner(Account account, NexusUserDetails principal) {
        if (!account.getOwner().getId().equals(principal.getUserId())) {
            throw new NexusException(HttpStatus.FORBIDDEN, "You do not own this account");
        }
    }

    private String sanitizeNote(String note, String fallback) {
        if (note == null || note.isBlank()) {
            return fallback;
        }
        return note.trim();
    }

    private String generateTxCode() {
        return "TX-" + (100000 + RANDOM.nextInt(900000));
    }
}