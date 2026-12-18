package com.nexusbank.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexusbank.domain.entity.*;
import com.nexusbank.domain.enums.RoleName;
import com.nexusbank.domain.enums.TraceEventType;
import com.nexusbank.dto.BankingDtos.*;
import com.nexusbank.exception.NexusException;
import com.nexusbank.repository.*;
import com.nexusbank.security.NexusUserDetails;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TraceService {
    private final TraceEventRepository traceEventRepository;
    private final TransactionRepository transactionRepository;
    private final RiskFlagRepository riskFlagRepository;
    private final ReviewRepository reviewRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final ObjectMapper objectMapper;

    public TraceService(
            TraceEventRepository traceEventRepository,
            TransactionRepository transactionRepository,
            RiskFlagRepository riskFlagRepository,
            ReviewRepository reviewRepository,
            LedgerEntryRepository ledgerEntryRepository,
            ObjectMapper objectMapper) {
        this.traceEventRepository = traceEventRepository;
        this.transactionRepository = transactionRepository;
        this.riskFlagRepository = riskFlagRepository;
        this.reviewRepository = reviewRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void recordEvent(Transaction tx, TraceEventType type, String actorEmail, String actorRole, Map<String, Object> details) {
        int nextSeq = traceEventRepository.countByTransactionId(tx.getId()) + 1;
        String json;
        try {
            json = objectMapper.writeValueAsString(details == null ? Map.of() : details);
        } catch (JsonProcessingException e) {
            json = "{}";
        }
        TraceEvent event = new TraceEvent(
                UUID.randomUUID(),
                tx,
                nextSeq,
                type,
                actorEmail,
                actorRole,
                json,
                Instant.now().truncatedTo(ChronoUnit.MILLIS)
        );
        traceEventRepository.save(event);
    }

    @Transactional(readOnly = true)
    public TraceResponse findTrace(String identifier, NexusUserDetails principal) {
        Transaction tx = resolveTransaction(identifier);
        enforceVisibility(tx, principal);

        List<TraceEventDto> events = traceEventRepository.findByTransactionIdOrderBySequenceNoAsc(tx.getId())
                .stream()
                .map(e -> new TraceEventDto(
                        e.getId(),
                        e.getSequenceNo(),
                        e.getEventType(),
                        e.getActorEmail(),
                        e.getActorRole(),
                        e.getDetailsJson(),
                        e.getOccurredAt()
                ))
                .toList();

        LedgerEntryDto ledgerDto = ledgerEntryRepository.findByTransactionId(tx.getId())
                .map(l -> new LedgerEntryDto(
                        l.getId(),
                        l.getEntryIndex(),
                        tx.getId(),
                        tx.getTxCode(),
                        tx.getAmount(),
                        tx.getStatus(),
                        l.getCanonicalPayload(),
                        l.getPreviousHash(),
                        l.getCurrentHash(),
                        l.getRecordedAt()
                ))
                .orElse(null);

        return new TraceResponse(toTransactionDto(tx, false), events, ledgerDto);
    }

    public TransactionDto toTransactionDto(Transaction tx, boolean idempotentReplay) {
        List<RiskFlagDto> flags = riskFlagRepository.findByTransactionIdOrderByCreatedAtAsc(tx.getId())
                .stream()
                .map(f -> new RiskFlagDto(f.getId(), f.getRuleCode(), f.getScoreImpact(), f.getReason(), f.getCreatedAt()))
                .toList();

        ReviewDto reviewDto = reviewRepository.findByTransactionId(tx.getId())
                .map(r -> new ReviewDto(
                        r.getId(),
                        r.getReviewer().getFullName(),
                        r.getReviewer().getEmail(),
                        r.getDecision(),
                        r.getNotes(),
                        r.getDecidedAt()
                ))
                .orElse(null);

        return new TransactionDto(
                tx.getId(),
                tx.getRequestId(),
                tx.getTraceId(),
                tx.getTxCode(),
                tx.getTransactionType(),
                tx.getAmount(),
                tx.getCurrency(),
                tx.getStatus(),
                tx.getNote(),
                tx.getRiskScore(),
                tx.getSenderAccount() != null ? tx.getSenderAccount().getAccountNumber() : null,
                tx.getSenderAccount() != null ? tx.getSenderAccount().getOwner().getFullName() : null,
                tx.getReceiverAccount() != null ? tx.getReceiverAccount().getAccountNumber() : null,
                tx.getReceiverAccount() != null ? tx.getReceiverAccount().getOwner().getFullName() : null,
                idempotentReplay,
                flags,
                reviewDto,
                tx.getCreatedAt(),
                tx.getUpdatedAt()
        );
    }

    private Transaction resolveTransaction(String raw) {
        String query = raw == null ? "" : raw.trim();
        if (query.isEmpty()) {
            throw new NexusException(HttpStatus.BAD_REQUEST, "Search identifier cannot be empty");
        }
        try {
            UUID uuid = UUID.fromString(query);
            return transactionRepository.findByTraceId(uuid)
                    .or(() -> transactionRepository.findById(uuid))
                    .or(() -> transactionRepository.findByRequestId(uuid))
                    .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "No transaction or trace found for identifier"));
        } catch (IllegalArgumentException ignored) {
            return transactionRepository.findByTxCodeIgnoreCase(query)
                    .orElseThrow(() -> new NexusException(HttpStatus.NOT_FOUND, "No transaction found with code " + query));
        }
    }

    private void enforceVisibility(Transaction tx, NexusUserDetails principal) {
        if (principal.getRole() != RoleName.CUSTOMER) {
            return;
        }
        UUID uid = principal.getUserId();
        boolean isSenderOwner = tx.getSenderAccount() != null && tx.getSenderAccount().getOwner().getId().equals(uid);
        boolean isReceiverOwner = tx.getReceiverAccount() != null && tx.getReceiverAccount().getOwner().getId().equals(uid);
        boolean isCreator = tx.getCreatedBy().getId().equals(uid);
        if (!isSenderOwner && !isReceiverOwner && !isCreator) {
            throw new NexusException(HttpStatus.FORBIDDEN, "You are not authorized to inspect this transaction trace");
        }
    }
}