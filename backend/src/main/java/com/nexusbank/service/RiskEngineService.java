package com.nexusbank.service;

import com.nexusbank.domain.entity.Account;
import com.nexusbank.domain.entity.RiskRule;
import com.nexusbank.repository.RiskRuleRepository;
import com.nexusbank.repository.TransactionRepository;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RiskEngineService {
    public record TriggeredRule(RiskRule rule, int scoreImpact, String reason) {}
    public record RiskEvaluation(int totalScore, List<TriggeredRule> triggeredRules) {
        public boolean isHeld() {
            return !triggeredRules.isEmpty();
        }
    }

    private final RiskRuleRepository riskRuleRepository;
    private final TransactionRepository transactionRepository;

    public RiskEngineService(RiskRuleRepository riskRuleRepository, TransactionRepository transactionRepository) {
        this.riskRuleRepository = riskRuleRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public RiskEvaluation evaluateTransfer(Account sender, Account receiver, BigDecimal amount) {
        List<RiskRule> rules = riskRuleRepository.findAllByOrderByRuleCodeAsc();
        List<TriggeredRule> triggered = new ArrayList<>();
        int score = 0;

        for (RiskRule rule : rules) {
            if (!rule.isEnabled()) {
                continue;
            }
            switch (rule.getRuleCode()) {
                case "AMOUNT_THRESHOLD" -> {
                    BigDecimal threshold = rule.getThresholdAmount() != null ? rule.getThresholdAmount() : new BigDecimal("100000.00");
                    if (amount.compareTo(threshold) > 0) {
                        score += rule.getRiskPoints();
                        triggered.add(new TriggeredRule(
                                rule,
                                rule.getRiskPoints(),
                                "High amount threshold: Transfer of " + formatPkr(amount)
                                        + " exceeds the configured review threshold of " + formatPkr(threshold) + "."
                        ));
                    }
                }
                case "VELOCITY_CHECK" -> {
                    int maxCount = rule.getVelocityCount() != null ? rule.getVelocityCount() : 3;
                    int windowMins = rule.getVelocityWindowMinutes() != null ? rule.getVelocityWindowMinutes() : 5;
                    Instant since = Instant.now().minus(windowMins, ChronoUnit.MINUTES);
                    long recentCount = transactionRepository.countRecentBySender(sender.getId(), since);
                    if (recentCount >= maxCount) {
                        score += rule.getRiskPoints();
                        triggered.add(new TriggeredRule(
                                rule,
                                rule.getRiskPoints(),
                                "Velocity threshold: " + recentCount + " transfers were already initiated from "
                                        + sender.getAccountNumber() + " within the last " + windowMins + " minutes."
                        ));
                    }
                }
                case "FIRST_TIME_RECIPIENT" -> {
                    BigDecimal minAmount = rule.getThresholdAmount() != null ? rule.getThresholdAmount() : new BigDecimal("25000.00");
                    boolean hasPrior = transactionRepository.existsPriorCompletedTransfer(sender.getId(), receiver.getId());
                    if (!hasPrior && amount.compareTo(minAmount) > 0) {
                        score += rule.getRiskPoints();
                        triggered.add(new TriggeredRule(
                                rule,
                                rule.getRiskPoints(),
                                "First-time recipient: Account " + sender.getAccountNumber()
                                        + " has no prior completed transfers to " + receiver.getOwner().getFullName()
                                        + " (" + receiver.getAccountNumber() + "), and the amount exceeds " + formatPkr(minAmount) + "."
                        ));
                    }
                }
                default -> {
                    // Extensible for additional rules
                }
            }
        }

        return new RiskEvaluation(Math.min(100, score), triggered);
    }

    private String formatPkr(BigDecimal val) {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return "PKR " + nf.format(val);
    }
}