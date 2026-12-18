package com.nexusbank.service;

import com.nexusbank.domain.entity.*;
import com.nexusbank.domain.enums.*;
import com.nexusbank.dto.BankingDtos.*;
import com.nexusbank.exception.NexusException;
import com.nexusbank.repository.*;
import com.nexusbank.security.NexusUserDetails;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewService {
    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final ReviewRepository reviewRepository;
    private final TraceService traceService;
    private final LedgerService ledgerService;
    private final NotificationAdapter notificationAdapter;

    public ReviewService(
            TransactionRepository transactionRepository,
            AccountRepository accountRepository,
            UserRepository userRepository,
            ReviewRepository reviewRepository,
            TraceService traceService,
            LedgerService ledgerService,
            NotificationAdapter notificationAdapter) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.reviewRepository = reviewRepository;
        this.traceService = traceService;
        this.ledgerService = ledgerService;
        this.notificationAdapter = notificationAdapter;
    }

    @Transactional(readOnly = true)
    public List<TransactionDto> getHeldQueue() {
        return transactionRepository.findByStatusOrderByCreatedAtDesc(TransactionStatus.HELD)
                .stream()
                .map(tx -> traceService.toTransactionDto(tx, false))
                .toList();
    }

    @Transactional
    public TransactionDto decide(UUID transactionId, ReviewDecisionRequest request, NexusUserDetails principal) {
        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Transaction not found"));

        if (tx.getStatus() != TransactionStatus.HELD) {
            throw new NexusException(HttpStatus.CONFLICT, "Only HELD transactions can be reviewed");
        }
        if (reviewRepository.findByTransactionId(tx.getId()).isPresent()) {
            throw new NexusException(HttpStatus.CONFLICT, "This transaction has already been reviewed");
        }

        User reviewer = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new NexusException(HttpStatus.UNAUTHORIZED, "Reviewer account not found"));

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        if (request.decision() == ReviewDecision.APPROVED) {
            UUID senderId = tx.getSenderAccount().getId();
            UUID receiverId = tx.getReceiverAccount().getId();
            UUID firstId = senderId.compareTo(receiverId) < 0 ? senderId : receiverId;
            UUID secondId = firstId.equals(senderId) ? receiverId : senderId;

            Account first = accountRepository.findByIdForUpdate(firstId)
                    .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Account missing"));
            Account second = accountRepository.findByIdForUpdate(secondId)
                    .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "Account missing"));

            Account sender = first.getId().equals(senderId) ? first : second;
            Account receiver = first.getId().equals(receiverId) ? first : second;

            if (sender.getBalance().compareTo(tx.getAmount()) < 0) {
                throw new NexusException(HttpStatus.BAD_REQUEST,
                        "Sender balance is no longer sufficient to settle this held transfer");
            }

            sender.debit(tx.getAmount());
            receiver.credit(tx.getAmount());
            accountRepository.save(sender);
            accountRepository.save(receiver);

            tx.setStatus(TransactionStatus.RECORDED, now);
            transactionRepository.save(tx);

            Review review = new Review(UUID.randomUUID(), tx, reviewer, ReviewDecision.APPROVED, request.notes().trim(), now);
            reviewRepository.save(review);

            traceService.recordEvent(tx, TraceEventType.REVIEW_APPROVED, reviewer.getEmail(), principal.getRole().name(),
                    Map.of("notes", request.notes().trim()));
            ledgerService.appendEntry(tx);
            traceService.recordEvent(tx, TraceEventType.LEDGER_RECORDED, "ledger-service@nexusbank.internal", "SYSTEM",
                    Map.of("txCode", tx.getTxCode()));
            notificationAdapter.notifyStatus(tx, "Held transfer approved by reviewer and settled.");
        } else {
            tx.setStatus(TransactionStatus.REJECTED, now);
            transactionRepository.save(tx);

            Review review = new Review(UUID.randomUUID(), tx, reviewer, ReviewDecision.REJECTED, request.notes().trim(), now);
            reviewRepository.save(review);

            traceService.recordEvent(tx, TraceEventType.REVIEW_REJECTED, reviewer.getEmail(), principal.getRole().name(),
                    Map.of("notes", request.notes().trim()));
            ledgerService.appendEntry(tx);
            traceService.recordEvent(tx, TraceEventType.LEDGER_RECORDED, "ledger-service@nexusbank.internal", "SYSTEM",
                    Map.of("txCode", tx.getTxCode(), "disposition", "REJECTED"));
            notificationAdapter.notifyStatus(tx, "Held transfer rejected by fraud reviewer; balances unchanged.");
        }

        return traceService.toTransactionDto(tx, false);
    }
}