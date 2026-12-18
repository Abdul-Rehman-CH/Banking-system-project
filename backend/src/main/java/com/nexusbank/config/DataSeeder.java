package com.nexusbank.config;

import com.nexusbank.domain.entity.*;
import com.nexusbank.domain.enums.*;
import com.nexusbank.repository.*;
import com.nexusbank.service.LedgerService;
import com.nexusbank.service.TraceService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataSeeder implements CommandLineRunner {
    private final boolean seedEnabled;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final RiskRuleRepository riskRuleRepository;
    private final RiskFlagRepository riskFlagRepository;
    private final TransactionRepository transactionRepository;
    private final KametiCircleRepository kametiCircleRepository;
    private final KametiMemberRepository kametiMemberRepository;
    private final TraceService traceService;
    private final LedgerService ledgerService;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(
            @Value("${nexusbank.demo.seed-enabled:true}") boolean seedEnabled,
            RoleRepository roleRepository,
            UserRepository userRepository,
            AccountRepository accountRepository,
            RiskRuleRepository riskRuleRepository,
            RiskFlagRepository riskFlagRepository,
            TransactionRepository transactionRepository,
            KametiCircleRepository kametiCircleRepository,
            KametiMemberRepository kametiMemberRepository,
            TraceService traceService,
            LedgerService ledgerService,
            PasswordEncoder passwordEncoder) {
        this.seedEnabled = seedEnabled;
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.riskRuleRepository = riskRuleRepository;
        this.riskFlagRepository = riskFlagRepository;
        this.transactionRepository = transactionRepository;
        this.kametiCircleRepository = kametiCircleRepository;
        this.kametiMemberRepository = kametiMemberRepository;
        this.traceService = traceService;
        this.ledgerService = ledgerService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!seedEnabled || roleRepository.count() > 0) {
            return;
        }

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        Role customerRole = roleRepository.save(new Role(UUID.randomUUID(), RoleName.CUSTOMER, "Simulated banking customer"));
        Role reviewerRole = roleRepository.save(new Role(UUID.randomUUID(), RoleName.REVIEWER, "Fraud analyst reviewing held transactions"));
        Role adminRole = roleRepository.save(new Role(UUID.randomUUID(), RoleName.ADMIN, "System and risk-rule administrator"));
        Role auditorRole = roleRepository.save(new Role(UUID.randomUUID(), RoleName.AUDITOR, "Read-only compliance and ledger auditor"));

        String demoPass = passwordEncoder.encode("Nexus@2026!");

        User abdul = userRepository.save(new User(UUID.randomUUID(), "Abdul Rehman", "abdul@nexusbank.demo", demoPass, customerRole, now));
        User sara = userRepository.save(new User(UUID.randomUUID(), "Sara Ahmed", "sara@nexusbank.demo", demoPass, customerRole, now));
        User mariam = userRepository.save(new User(UUID.randomUUID(), "Mariam Khan", "mariam@nexusbank.demo", demoPass, customerRole, now));
        User hamza = userRepository.save(new User(UUID.randomUUID(), "Hamza Goreja", "hamza@nexusbank.demo", demoPass, customerRole, now));
        User reviewer = userRepository.save(new User(UUID.randomUUID(), "Ghilman Tariq", "reviewer@nexusbank.demo", demoPass, reviewerRole, now));
        User admin = userRepository.save(new User(UUID.randomUUID(), "Nexus Admin", "admin@nexusbank.demo", demoPass, adminRole, now));
        User auditor = userRepository.save(new User(UUID.randomUUID(), "Abdullah Raza", "auditor@nexusbank.demo", demoPass, auditorRole, now));

        Account abdulAcc = accountRepository.save(new Account(
                UUID.randomUUID(), abdul, "NX-1001-4281", "Primary Checking Account", new BigDecimal("148290.8000"), now));
        Account saraAcc = accountRepository.save(new Account(
                UUID.randomUUID(), sara, "NX-1002-7714", "Personal Savings Account", new BigDecimal("92500.0000"), now));
        Account mariamAcc = accountRepository.save(new Account(
                UUID.randomUUID(), mariam, "NX-1003-8820", "Everyday Checking Account", new BigDecimal("64000.0000"), now));
        Account hamzaAcc = accountRepository.save(new Account(
                UUID.randomUUID(), hamza, "NX-1004-4901", "Salary Checking Account", new BigDecimal("115000.0000"), now));
        Account kametiPool = accountRepository.save(new Account(
                UUID.randomUUID(), admin, "NX-POOL-0428", "Kameti Circle Escrow Pool", new BigDecimal("275000.0000"), now));

        RiskRule amountRule = riskRuleRepository.save(new RiskRule(
                UUID.randomUUID(),
                "AMOUNT_THRESHOLD",
                "High Amount Threshold",
                "Flags transfers exceeding the configured PKR single-transfer ceiling for human review.",
                true,
                new BigDecimal("100000.0000"),
                null,
                null,
                45,
                now
        ));

        RiskRule velocityRule = riskRuleRepository.save(new RiskRule(
                UUID.randomUUID(),
                "VELOCITY_CHECK",
                "Rapid Transfer Velocity",
                "Flags accounts initiating repeated transfers within a short sliding time window.",
                true,
                null,
                3,
                5,
                35,
                now
        ));

        RiskRule firstTimeRule = riskRuleRepository.save(new RiskRule(
                UUID.randomUUID(),
                "FIRST_TIME_RECIPIENT",
                "First-Time Recipient Guard",
                "Flags transfers above threshold sent to a recipient with no prior completed history.",
                true,
                new BigDecimal("25000.0000"),
                null,
                null,
                40,
                now
        ));

        // Seed 2 recorded transactions in hash chain + 1 held transaction for Reviewer queue
        Transaction tx1 = transactionRepository.save(new Transaction(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "TX-894018",
                null, abdulAcc, TransactionType.DEPOSIT, new BigDecimal("50000.0000"),
                TransactionStatus.RECORDED, "Initial simulated payroll deposit", 0, abdul,
                now.minus(2, ChronoUnit.DAYS)
        ));
        traceService.recordEvent(tx1, TraceEventType.REQUEST_RECEIVED, abdul.getEmail(), "CUSTOMER", Map.of("amount", 50000));
        traceService.recordEvent(tx1, TraceEventType.REQUEST_VALIDATED, abdul.getEmail(), "CUSTOMER", Map.of("account", abdulAcc.getAccountNumber()));
        ledgerService.appendEntry(tx1);
        traceService.recordEvent(tx1, TraceEventType.LEDGER_RECORDED, "ledger-service@nexusbank.internal", "SYSTEM", Map.of("txCode", tx1.getTxCode()));
        traceService.recordEvent(tx1, TraceEventType.NOTIFICATION_DISPATCHED, "notification-adapter@nexusbank.internal", "SYSTEM", Map.of("status", "RECORDED"));

        Transaction tx2 = transactionRepository.save(new Transaction(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "TX-894019",
                abdulAcc, saraAcc, TransactionType.TRANSFER, new BigDecimal("15000.0000"),
                TransactionStatus.RECORDED, "Project UI asset reimbursement", 0, abdul,
                now.minus(1, ChronoUnit.DAYS)
        ));
        traceService.recordEvent(tx2, TraceEventType.REQUEST_RECEIVED, abdul.getEmail(), "CUSTOMER", Map.of("amount", 15000));
        traceService.recordEvent(tx2, TraceEventType.REQUEST_VALIDATED, abdul.getEmail(), "CUSTOMER", Map.of("receiver", saraAcc.getAccountNumber()));
        traceService.recordEvent(tx2, TraceEventType.RISK_CHECKED, "risk-engine@nexusbank.internal", "SYSTEM", Map.of("outcome", "PASS", "riskScore", 0));
        traceService.recordEvent(tx2, TraceEventType.AUTO_APPROVED, "risk-engine@nexusbank.internal", "SYSTEM", Map.of("txCode", tx2.getTxCode()));
        ledgerService.appendEntry(tx2);
        traceService.recordEvent(tx2, TraceEventType.LEDGER_RECORDED, "ledger-service@nexusbank.internal", "SYSTEM", Map.of("txCode", tx2.getTxCode()));
        traceService.recordEvent(tx2, TraceEventType.NOTIFICATION_DISPATCHED, "notification-adapter@nexusbank.internal", "SYSTEM", Map.of("status", "RECORDED"));

        Transaction heldTx = transactionRepository.save(new Transaction(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "TX-894021",
                abdulAcc, mariamAcc, TransactionType.TRANSFER, new BigDecimal("84500.0000"),
                TransactionStatus.HELD, "Consulting settlement to Mariam Khan", 40, abdul,
                now.minus(25, ChronoUnit.MINUTES)
        ));
        riskFlagRepository.save(new RiskFlag(
                UUID.randomUUID(),
                heldTx,
                firstTimeRule,
                firstTimeRule.getRuleCode(),
                40,
                "First-time recipient: Account NX-1001-4281 has no prior completed transfers to Mariam Khan (NX-1003-8820), and the amount exceeds PKR 25,000.00.",
                now.minus(25, ChronoUnit.MINUTES)
        ));
        traceService.recordEvent(heldTx, TraceEventType.REQUEST_RECEIVED, abdul.getEmail(), "CUSTOMER", Map.of("amount", 84500));
        traceService.recordEvent(heldTx, TraceEventType.REQUEST_VALIDATED, abdul.getEmail(), "CUSTOMER", Map.of("receiver", mariamAcc.getAccountNumber()));
        traceService.recordEvent(heldTx, TraceEventType.RISK_CHECKED, "risk-engine@nexusbank.internal", "SYSTEM", Map.of("outcome", "HOLD", "riskScore", 40));
        traceService.recordEvent(heldTx, TraceEventType.HELD_FOR_REVIEW, "risk-engine@nexusbank.internal", "SYSTEM", Map.of("rule", "FIRST_TIME_RECIPIENT"));
        traceService.recordEvent(heldTx, TraceEventType.NOTIFICATION_DISPATCHED, "notification-adapter@nexusbank.internal", "SYSTEM", Map.of("status", "HELD"));

        // Seed Kameti Circle (KMT-0428)
        KametiCircle circle = kametiCircleRepository.save(new KametiCircle(
                UUID.randomUUID(),
                "KMT-0428",
                "Nexus Kameti Circle",
                new BigDecimal("400000.0000"),
                new BigDecimal("50000.0000"),
                8,
                new BigDecimal("275000.0000"),
                "December 2026 Cycle",
                LocalDate.of(2026, 12, 20),
                kametiPool,
                now
        ));

        List<KametiMember> members = List.of(
                new KametiMember(UUID.randomUUID(), circle, abdul, "Abdul Rehman", "AR", 1, "December 2026", ContributionStatus.DUE, true),
                new KametiMember(UUID.randomUUID(), circle, sara, "Sara Ahmed", "SA", 2, "January 2027", ContributionStatus.PAID, false),
                new KametiMember(UUID.randomUUID(), circle, hamza, "Hamza Goreja", "HG", 3, "February 2027", ContributionStatus.PAID, false),
                new KametiMember(UUID.randomUUID(), circle, null, "Ghilman Malik", "GM", 4, "March 2027", ContributionStatus.DUE, false),
                new KametiMember(UUID.randomUUID(), circle, mariam, "Mariam Khan", "MK", 5, "April 2027", ContributionStatus.PAID, false),
                new KametiMember(UUID.randomUUID(), circle, null, "Zainab Ali", "ZA", 6, "May 2027", ContributionStatus.PAID, false),
                new KametiMember(UUID.randomUUID(), circle, null, "Bilal Qureshi", "BQ", 7, "June 2027", ContributionStatus.PAID, false),
                new KametiMember(UUID.randomUUID(), circle, null, "Usman Farooq", "UF", 8, "July 2027", ContributionStatus.PAID, false)
        );
        kametiMemberRepository.saveAll(members);
    }
}