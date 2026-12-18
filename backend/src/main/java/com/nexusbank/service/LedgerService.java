package com.nexusbank.service;

import com.nexusbank.domain.entity.LedgerEntry;
import com.nexusbank.domain.entity.LedgerState;
import com.nexusbank.domain.entity.Transaction;
import com.nexusbank.dto.BankingDtos.LedgerEntryDto;
import com.nexusbank.dto.BankingDtos.LedgerVerificationResponse;
import com.nexusbank.repository.LedgerEntryRepository;
import com.nexusbank.repository.LedgerStateRepository;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LedgerService {
    public static final String GENESIS_HASH = "0000000000000000000000000000000000000000000000000000000000000000";

    private final LedgerEntryRepository ledgerEntryRepository;
    private final LedgerStateRepository ledgerStateRepository;

    public LedgerService(LedgerEntryRepository ledgerEntryRepository, LedgerStateRepository ledgerStateRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.ledgerStateRepository = ledgerStateRepository;
    }

    @Transactional
    public LedgerEntry appendEntry(Transaction tx) {
        LedgerState state = ledgerStateRepository.findSingletonForUpdate()
                .orElseThrow(() -> new IllegalStateException("Ledger state singleton missing"));

        long nextIndex = state.getLastEntryIndex() + 1;
        String previousHash = state.getLastHash();
        Instant recordedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        String canonicalPayload = buildCanonicalPayload(tx);
        String currentHash = computeEntryHash(nextIndex, canonicalPayload, recordedAt, previousHash);

        LedgerEntry entry = new LedgerEntry(
                UUID.randomUUID(),
                nextIndex,
                tx,
                canonicalPayload,
                previousHash,
                currentHash,
                recordedAt
        );
        ledgerEntryRepository.save(entry);

        state.setLastEntryIndex(nextIndex);
        state.setLastHash(currentHash);
        ledgerStateRepository.save(state);
        return entry;
    }

    @Transactional(readOnly = true)
    public LedgerVerificationResponse verifyChain() {
        List<LedgerEntry> entries = ledgerEntryRepository.findAllOrderedWithTransaction();
        List<LedgerEntryDto> dtos = entries.stream().map(this::toDto).toList();

        String expectedPrevHash = GENESIS_HASH;
        long expectedIndex = 1L;

        for (LedgerEntry entry : entries) {
            if (entry.getEntryIndex() != expectedIndex) {
                return new LedgerVerificationResponse(
                        false,
                        entries.size(),
                        entry.getEntryIndex(),
                        entry.getId(),
                        "index=" + expectedIndex,
                        "index=" + entry.getEntryIndex(),
                        "Sequence gap detected at ledger entry #" + entry.getEntryIndex(),
                        Instant.now(),
                        dtos
                );
            }

            if (!expectedPrevHash.equals(entry.getPreviousHash())) {
                return new LedgerVerificationResponse(
                        false,
                        entries.size(),
                        entry.getEntryIndex(),
                        entry.getId(),
                        expectedPrevHash,
                        entry.getPreviousHash(),
                        "Previous-hash link mismatch detected at entry #" + entry.getEntryIndex(),
                        Instant.now(),
                        dtos
                );
            }

            String expectedPayloadFromTx = buildCanonicalPayload(entry.getTransaction());
            if (!expectedPayloadFromTx.equals(entry.getCanonicalPayload())) {
                return new LedgerVerificationResponse(
                        false,
                        entries.size(),
                        entry.getEntryIndex(),
                        entry.getId(),
                        expectedPayloadFromTx,
                        entry.getCanonicalPayload(),
                        "Stored transaction or payload tampering detected at entry #" + entry.getEntryIndex(),
                        Instant.now(),
                        dtos
                );
            }

            String recomputedHash = computeEntryHash(
                    entry.getEntryIndex(),
                    entry.getCanonicalPayload(),
                    entry.getRecordedAt().truncatedTo(ChronoUnit.MILLIS),
                    entry.getPreviousHash()
            );

            if (!recomputedHash.equals(entry.getCurrentHash())) {
                return new LedgerVerificationResponse(
                        false,
                        entries.size(),
                        entry.getEntryIndex(),
                        entry.getId(),
                        recomputedHash,
                        entry.getCurrentHash(),
                        "SHA-256 hash mismatch detected at entry #" + entry.getEntryIndex() + " (" + entry.getTransaction().getTxCode() + ")",
                        Instant.now(),
                        dtos
                );
            }

            expectedPrevHash = entry.getCurrentHash();
            expectedIndex++;
        }

        return new LedgerVerificationResponse(
                true,
                entries.size(),
                null,
                null,
                null,
                null,
                entries.isEmpty()
                        ? "Ledger initialized at genesis state (0 entries)"
                        : "All " + entries.size() + " ledger entries verified cleanly against SHA-256 hash chain",
                Instant.now(),
                dtos
        );
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryDto> listEntries() {
        return ledgerEntryRepository.findAllOrderedWithTransaction()
                .stream()
                .map(this::toDto)
                .toList();
    }

    public String buildCanonicalPayload(Transaction tx) {
        String sender = tx.getSenderAccount() != null ? tx.getSenderAccount().getId().toString() : "SYSTEM";
        String receiver = tx.getReceiverAccount() != null ? tx.getReceiverAccount().getId().toString() : "SYSTEM";
        String amount = tx.getAmount().setScale(4, RoundingMode.HALF_UP).toPlainString();
        return String.join("|",
                tx.getId().toString(),
                tx.getRequestId().toString(),
                tx.getTraceId().toString(),
                tx.getTxCode(),
                tx.getTransactionType().name(),
                sender,
                receiver,
                amount,
                tx.getCurrency(),
                tx.getStatus().name()
        );
    }

    public String computeEntryHash(long entryIndex, String canonicalPayload, Instant recordedAt, String previousHash) {
        String raw = entryIndex + "|" + canonicalPayload + "|" + recordedAt.truncatedTo(ChronoUnit.MILLIS).toString() + "|" + previousHash;
        return sha256Hex(raw);
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private LedgerEntryDto toDto(LedgerEntry entry) {
        Transaction tx = entry.getTransaction();
        return new LedgerEntryDto(
                entry.getId(),
                entry.getEntryIndex(),
                tx.getId(),
                tx.getTxCode(),
                tx.getAmount(),
                tx.getStatus(),
                entry.getCanonicalPayload(),
                entry.getPreviousHash(),
                entry.getCurrentHash(),
                entry.getRecordedAt()
        );
    }
}