package com.nexusbank.service;

import com.nexusbank.domain.entity.*;
import com.nexusbank.domain.enums.*;
import com.nexusbank.dto.BankingDtos.*;
import com.nexusbank.exception.NexusException;
import com.nexusbank.repository.*;
import com.nexusbank.security.NexusUserDetails;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final RiskEngineService riskEngineService;
    private final RiskFlagRepository riskFlagRepository;
    private final TraceService traceService;
    private final LedgerService ledgerService;
    private final NotificationAdapter notificationAdapter;

    public TransferService(
            TransactionRepository transactionRepository,
            AccountRepository accountRepository,
            UserRepository userRepository,
            RiskEngineService riskEngineService,
            RiskFlagRepository riskFlagRepository,
            TraceService traceService,
            LedgerService ledgerService,
            NotificationAdapter notificationAdapter) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.riskEngineService = riskEngineService;
        this.riskFlagRepository = riskFlagRepository;
        this.traceService = traceService;
        this.ledgerService = ledgerService;
        this.notificationAdapter = notificationAdapter;
    }

    @Transactional
    public TransactionDto submitTransfer(TransferRequest request, NexusUserDetails principal) {
        // 1. Duplicate-request protection BEFORE any risk work or balance mutation
        Optional<Transaction> existing = transactionRepository.findByRequestId(request.requestId());
        if (existing.isPresent()) {
            Transaction prior = existing.get();
            if (!prior.getCreatedBy().getId().equals(principal.getUserId())) {
                throw new NexusException(HttpStatus.FORBIDDEN, "Request ID belongs to another user");
            }
            return traceService.toTransactionDto(prior, true);
        }

        // 2. Load sender & receiver and enforce ownership + validation
        Account senderPreview = accountRepository.findById(request.senderAccountId())
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Sender account not found"));

        if (!senderPreview.getOwner().getId().equals(principal.getUserId())) {
            throw new NexusException(HttpStatus.FORBIDDEN, "You can only initiate transfers from your own account");
        }

        Account receiverPreview = accountRepository.findByAccountNumber(request.receiverAccountNumber().trim())
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Recipient account number not found"));

        if (senderPreview.getId().equals(receiverPreview.getId())) {
            throw new NexusException(HttpStatus.BAD_REQUEST, "Sender and recipient accounts must be different");
        }
        if (senderPreview.getStatus() != AccountStatus.ACTIVE || receiverPreview.getStatus() != AccountStatus.ACTIVE) {
            throw new NexusException(HttpStatus.BAD_REQUEST, "Both sender and recipient accounts must be active");
        }
        if (request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new NexusException(HttpStatus.BAD_REQUEST, "Transfer amount must be positive");
        }
        if (senderPreview.getBalance().compareTo(request.amount()) < 0) {
            throw new NexusException(HttpStatus.BAD_REQUEST, "Insufficient balance in sender account");
        }

        User actor = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new NexusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));

        // 3. Evaluate risk rules BEFORE moving money (so holds never require reversal)
        RiskEngineService.RiskEvaluation riskEval =
                riskEngineService.evaluateTransfer(senderPreview, receiverPreview, request.amount());

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        String txCode = "TX-" + (100000 + RANDOM.nextInt(900000));

        if (riskEval.isHeld()) {
            Transaction heldTx = new Transaction(
                    UUID.randomUUID(),
                    request.requestId(),
                    UUID.randomUUID(),
                    txCode,
                    senderPreview,
                    receiverPreview,
                    TransactionType.TRANSFER,
                    request.amount(),
                    TransactionStatus.HELD,
                    sanitizeNote(request.note()),
                    riskEval.totalScore(),
                    actor,
                    now
            );
            transactionRepository.save(heldTx);

            for (RiskEngineService.TriggeredRule tr : riskEval.triggeredRules()) {
                riskFlagRepository.save(new RiskFlag(
                        UUID.randomUUID(),
                        heldTx,
                        tr.rule(),
                        tr.rule().getRuleCode(),
                        tr.scoreImpact(),
                        tr.reason(),
                        now
                ));
            }

            traceService.recordEvent(heldTx, TraceEventType.REQUEST_RECEIVED, actor.getEmail(), principal.getRole().name(),
                    Map.of("requestId", request.requestId().toString(), "amount", request.amount()));
            traceService.recordEvent(heldTx, TraceEventType.REQUEST_VALIDATED, actor.getEmail(), principal.getRole().name(),
                    Map.of("sender", senderPreview.getAccountNumber(), "receiver", receiverPreview.getAccountNumber()));
            traceService.recordEvent(heldTx, TraceEventType.RISK_CHECKED, "risk-engine@nexusbank.internal", "SYSTEM",
                    Map.of("outcome", "HOLD", "riskScore", riskEval.totalScore(), "flagCount", riskEval.triggeredRules().size()));
            traceService.recordEvent(heldTx, TraceEventType.HELD_FOR_REVIEW, "risk-engine@nexusbank.internal", "SYSTEM",
                    Map.of("reasons", riskEval.triggeredRules().stream().map(RiskEngineService.TriggeredRule::reason).toList()));
            notificationAdapter.notifyStatus(heldTx, "Transfer placed on explainable hold for reviewer inspection.");

            return traceService.toTransactionDto(heldTx, false);
        }

        // 4. Atomic Debit + Credit with deterministic lock ordering to prevent deadlocks
        UUID firstId = senderPreview.getId().compareTo(receiverPreview.getId()) < 0
                ? senderPreview.getId() : receiverPreview.getId();
        UUID secondId = firstId.equals(senderPreview.getId()) ? receiverPreview.getId() : senderPreview.getId();

        Account firstLocked = accountRepository.findByIdForUpdate(firstId)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Account missing during lock"));
        Account secondLocked = accountRepository.findByIdForUpdate(secondId)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Account missing during lock"));

        Account sender = firstLocked.getId().equals(senderPreview.getId()) ? firstLocked : secondLocked;
        Account receiver = firstLocked.getId().equals(receiverPreview.getId()) ? firstLocked : secondLocked;

        if (sender.getBalance().compareTo(request.amount()) < 0) {
            throw new NexusException(HttpStatus.BAD_REQUEST, "Insufficient balance in sender account");
        }

        sender.debit(request.amount());
        receiver.credit(request.amount());
        accountRepository.save(sender);
        accountRepository.save(receiver);

        Transaction recordedTx = new Transaction(
                UUID.randomUUID(),
                request.requestId(),
                UUID.randomUUID(),
                txCode,
                sender,
                receiver,
                TransactionType.TRANSFER,
                request.amount(),
                TransactionStatus.RECORDED,
                sanitizeNote(request.note()),
                0,
                actor,
                now
        );
        transactionRepository.save(recordedTx);

        traceService.recordEvent(recordedTx, TraceEventType.REQUEST_RECEIVED, actor.getEmail(), principal.getRole().name(),
                Map.of("requestId", request.requestId().toString(), "amount", request.amount()));
        traceService.recordEvent(recordedTx, TraceEventType.REQUEST_VALIDATED, actor.getEmail(), principal.getRole().name(),
                Map.of("sender", sender.getAccountNumber(), "receiver", receiver.getAccountNumber()));
        traceService.recordEvent(recordedTx, TraceEventType.RISK_CHECKED, "risk-engine@nexusbank.internal", "SYSTEM",
                Map.of("outcome", "PASS", "riskScore", 0));
        traceService.recordEvent(recordedTx, TraceEventType.AUTO_APPROVED, "risk-engine@nexusbank.internal", "SYSTEM",
                Map.of("debit", request.amount(), "credit", request.amount()));

        ledgerService.appendEntry(recordedTx);
        traceService.recordEvent(recordedTx, TraceEventType.LEDGER_RECORDED, "ledger-service@nexusbank.internal", "SYSTEM",
                Map.of("txCode", recordedTx.getTxCode()));
        notificationAdapter.notifyStatus(recordedTx, "Transfer of PKR " + request.amount() + " completed and recorded.");

        return traceService.toTransactionDto(recordedTx, false);
    }

    @Transactional(readOnly = true)
    public List<TransactionDto> listTransactions(NexusUserDetails principal) {
        List<Transaction> list = (principal.getRole() == RoleName.CUSTOMER)
                ? transactionRepository.findAllForUser(principal.getUserId())
                : transactionRepository.findAllWithAccounts();
        return list.stream().map(tx -> traceService.toTransactionDto(tx, false)).toList();
    }

    private String sanitizeNote(String note) {
        if (note == null || note.isBlank()) {
            return "Peer-to-peer transfer";
        }
        return note.trim();
    }
}