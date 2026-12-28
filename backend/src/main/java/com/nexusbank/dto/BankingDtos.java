package com.nexusbank.dto;

import com.nexusbank.domain.enums.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class BankingDtos {
    private BankingDtos() {}

    public record AccountDto(
            UUID accountId,
            String accountNumber,
            String accountLabel,
            BigDecimal balance,
            String currency,
            AccountStatus status,
            Long version,
            String ownerName,
            String ownerEmail
    ) {}

    public record RecipientDirectoryDto(
            UUID accountId,
            String accountNumber,
            String accountLabel,
            String ownerName
    ) {}

    public record TransferRequest(
            @NotNull(message = "requestId is required for duplicate protection") UUID requestId,
            @NotNull(message = "senderAccountId is required") UUID senderAccountId,
            @NotBlank(message = "receiverAccountNumber is required") @Size(max = 32) String receiverAccountNumber,
            @NotNull(message = "amount is required")
            @DecimalMin(value = "1.00", message = "Minimum transfer amount is PKR 1.00")
            @DecimalMax(value = "50000000.00", message = "Maximum transfer limit exceeded")
            @Digits(integer = 15, fraction = 2)
            BigDecimal amount,
            @Size(max = 240) String note
    ) {}

    public record DepositWithdrawRequest(
            @NotNull UUID requestId,
            @NotNull
            @DecimalMin(value = "1.00")
            @DecimalMax(value = "10000000.00")
            @Digits(integer = 15, fraction = 2)
            BigDecimal amount,
            @Size(max = 240) String note
    ) {}

    public record RiskFlagDto(
            UUID flagId,
            String ruleCode,
            int scoreImpact,
            String reason,
            Instant createdAt
    ) {}

    public record ReviewDto(
            UUID reviewId,
            String reviewerName,
            String reviewerEmail,
            ReviewDecision decision,
            String notes,
            Instant decidedAt
    ) {}

    public record TraceEventDto(
            UUID eventId,
            int sequenceNo,
            TraceEventType eventType,
            String actorEmail,
            String actorRole,
            String detailsJson,
            Instant occurredAt
    ) {}

    public record TransactionDto(
            UUID transactionId,
            UUID requestId,
            UUID traceId,
            String txCode,
            TransactionType transactionType,
            BigDecimal amount,
            String currency,
            TransactionStatus status,
            String note,
            int riskScore,
            String senderAccountNumber,
            String senderOwnerName,
            String receiverAccountNumber,
            String receiverOwnerName,
            boolean idempotentReplay,
            List<RiskFlagDto> riskFlags,
            ReviewDto review,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record TraceResponse(
            TransactionDto transaction,
            List<TraceEventDto> events,
            LedgerEntryDto ledgerEntry
    ) {}

    public record ReviewDecisionRequest(
            @NotNull ReviewDecision decision,
            @NotBlank(message = "Review notes are required for audit accountability")
            @Size(min = 5, max = 1000)
            String notes
    ) {}

    public record LedgerEntryDto(
            UUID entryId,
            long entryIndex,
            UUID transactionId,
            String txCode,
            BigDecimal amount,
            TransactionStatus finalStatus,
            String canonicalPayload,
            String previousHash,
            String currentHash,
            Instant recordedAt
    ) {}

    public record LedgerVerificationResponse(
            boolean valid,
            int totalEntries,
            Long firstBrokenIndex,
            UUID firstBrokenEntryId,
            String expectedHash,
            String actualHash,
            String message,
            Instant verifiedAt,
            List<LedgerEntryDto> entries
    ) {}

    public record RiskRuleDto(
            UUID ruleId,
            String ruleCode,
            String name,
            String description,
            boolean enabled,
            BigDecimal thresholdAmount,
            Integer velocityCount,
            Integer velocityWindowMinutes,
            int riskPoints,
            Instant updatedAt
    ) {}

    public record UpdateRiskRuleRequest(
            boolean enabled,
            @DecimalMin("0.00") @Digits(integer = 15, fraction = 2) BigDecimal thresholdAmount,
            @Min(1) @Max(100) Integer velocityCount,
            @Min(1) @Max(1440) Integer velocityWindowMinutes,
            @Min(1) @Max(100) int riskPoints
    ) {}

    public record UpdateUserStatusRequest(
            @NotNull UserStatus status,
            @NotNull RoleName role
    ) {}

    public record KametiMemberDto(
            UUID memberId,
            String displayName,
            String initials,
            int payoutOrder,
            String payoutMonthLabel,
            ContributionStatus contributionStatus,
            boolean nextPayout,
            boolean currentUser
    ) {}

    public record KametiCircleDto(
            UUID circleId,
            String circleCode,
            String name,
            BigDecimal targetAmount,
            BigDecimal monthlyAmount,
            int totalMembers,
            int paidMembersCount,
            BigDecimal collectedAmount,
            BigDecimal remainingAmount,
            double fundedPercent,
            String currentCycleLabel,
            LocalDate nextDueDate,
            String userPayoutTurn,
            String poolAccountNumber,
            List<KametiMemberDto> members,
            String status,
            int currentCycle
    ) {}

    public record KametiGroupDto(
            UUID circleId,
            String circleCode,
            String name,
            BigDecimal monthlyAmount,
            int totalMembers,
            int joinedMembers,
            String status,
            String creatorName,
            LocalDate nextDueDate,
            ContributionStatus myStatus
    ) {}

    public record KametiDueDto(
            UUID circleId,
            String name,
            BigDecimal amount,
            String cycleLabel,
            LocalDate dueDate
    ) {}

    public record KametiOverviewDto(
            List<KametiGroupDto> myGroups,
            List<KametiGroupDto> openGroups,
            List<KametiDueDto> pendingApprovals,
            boolean canCreate,
            int activeGroupCount,
            int maxGroups,
            BigDecimal autoPayThreshold
    ) {}

    public record KametiCreateRequest(
            @NotBlank @Size(max = 120) String name,
            @NotNull @DecimalMin("1000") @DecimalMax("100000") @Digits(integer = 6, fraction = 2) BigDecimal monthlyAmount,
            @Min(2) @Max(12) int totalMembers
    ) {}

    public record KametiContributeRequest(
            @NotNull UUID requestId,
            @NotNull UUID sourceAccountId
    ) {}

    public record DashboardSummaryDto(
            BigDecimal totalAvailableBalance,
            String primaryAccountNumber,
            UUID primaryAccountId,
            long totalTransactionsCount,
            long heldTransactionsCount,
            long ledgerEntriesCount,
            boolean ledgerHealthy,
            KametiCircleDto kametiSummary
    ) {}
}