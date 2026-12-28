# NexusBank — Implementation Notes

This document describes the implementation found in the supplied source tree. It distinguishes implemented behavior from design interpretation and known gaps; it is not a claim that the prototype is production-ready.

## 1. System design at a glance

NexusBank uses a conventional layered architecture:

```text
HTTP request
   |
   v
Controller  -- binds route/body, invokes use case
   |
   v
Service     -- validates business rules and coordinates work
   |
   +------> Domain entities (state and relationships)
   |
   +------> Repository interfaces (persistence)
   |
   +------> supporting services (risk, trace, ledger, notification)
   |
   v
DTO response
```

The browser application is a React SPA. It calls the REST API through `frontend/src/api/client.js`; the backend is a Spring Boot application using Spring MVC, Spring Security, Spring Data JPA, Flyway, and PostgreSQL.

### Main architectural decisions

1. **Separate frontend and backend.** React owns presentation and client-side navigation; Spring Boot owns authorization, validation, and authoritative business state.
2. **Controller/service/repository separation.** Controllers are intentionally thin; services coordinate domain operations; repositories abstract persistence.
3. **DTO boundary.** API payloads are records/classes in `dto`, rather than exposing JPA entities directly.
4. **Stateless authentication.** A JWT is sent as a Bearer token on API requests; the backend does not maintain an HTTP session.
5. **Database migrations own schema evolution.** Flyway runs `V1__init_schema.sql` and `V2__kameti_groups.sql`; Hibernate uses `ddl-auto: validate`.
6. **Transactional use cases.** Money movement, review decisions, Kameti contributions, and ledger append operations use Spring transaction boundaries.
7. **Risk checks precede money movement.** A flagged transfer is held without debiting funds, avoiding a debit-then-reversal workflow.
8. **Deterministic account lock order.** Transfer, settlement and Kameti code sorts account UUIDs before acquiring row locks to reduce deadlock risk when concurrent operations touch the same pair.
9. **Idempotency key.** `requestId` prevents a client retry from executing the same transfer twice (subject to database uniqueness/concurrency behavior).
10. **Explainability and auditability.** Risk flags explain why a transaction was held; trace events record the lifecycle; a SHA-256 hash chain detects changes relative to the stored chain.

## 2. Backend implementation inventory

Package root: `com.nexusbank`

### 2.1 Application and configuration

| Class | Methods / responsibility |
|---|---|
| `NexusBankApplication` | `main(String[] args)` — Spring Boot entry point. |
| `SecurityConfig` | `securityFilterChain(HttpSecurity)` configures stateless security, route authorization, headers, JWT filter, and exception handlers; `corsConfigurationSource()` configures allowed origins/methods/headers; `passwordEncoder()` provides BCrypt strength 12; `authenticationManager(AuthenticationConfiguration)` exposes the authentication manager. |
| `DataSeeder` | `run(String... args)` seeds demo roles, users, accounts, risk rules, Kameti data, and initial ledger state when demo seeding is enabled. Review the actual source before relying on seeded identities or balances. |

### 2.2 HTTP controllers

Controllers translate HTTP requests into service calls and DTO responses.

| Class | Operations |
|---|---|
| `AuthController` | `login`, `register`, `me`, `changePassword`, `toggleTwoFactor`. |
| `AccountController` | `listAccounts`, `listRecipients`, `deposit`, `withdraw`. |
| `TransferController` | `submitTransfer`, `listTransactions`. |
| `DashboardController` | `summary`. |
| `RiskReviewController` | `queue` — exposes held transactions for review. |
| `AdminController` | `listRiskRules`, `updateRiskRule`, `listUsers`, `updateUser`. |
| `TraceController` | `inspect(identifier)` — looks up transaction/trace data. |
| `LedgerController` | `entries`, `verify`. |
| `KametiController` | `getOverview`, `getCircle`, `create`, `join`, `contribute`. |
| `HealthController` | `health`. |

Controller annotations define exact route paths, HTTP verbs, validation, and role restrictions. The table summarizes operations rather than duplicating every annotation.

### 2.3 Core services and their methods

#### `AuthService`

- `login(LoginRequest)` — authenticates credentials, applies the login rate limiter, and returns authentication data.
- `register(RegisterRequest)` — creates a user and associated account data according to the implementation.
- `changePassword(userId, request)` — changes the authenticated user's password after validation.
- `toggleTwoFactor(userId, enabled)` — changes the user's two-factor-enabled flag.
- `getProfile(userId)` — retrieves a user's profile.
- `toProfile(User)` — maps a user to `UserProfileDto`.

**Important distinction:** the persisted 2FA flag/toggle is not equivalent to a complete MFA protocol. A complete flow needs enrollment, factor binding, challenge generation, delivery or authenticator verification, recovery, and enforcement at login.

#### `AccountService`

- `listVisibleAccounts(principal)` — returns accounts visible to the caller.
- `listRecipients(principal)` — returns the recipient directory.
- `deposit(accountId, request, principal)` — credits an owned account and records the operation.
- `withdraw(accountId, request, principal)` — debits an owned account after balance/ownership checks.
- `toDto(Account)` — maps an account to `AccountDto`.
- `enforceOwner(Account, principal)` — rejects access when the caller does not own the account.
- `sanitizeNote(note, fallback)` — normalizes an optional transaction note.
- `generateTxCode()` — generates a human-facing transaction code.

#### `TransferService`

- `submitTransfer(request, principal)` — orchestrates idempotency, validation, risk evaluation, account locking, debit/credit, transaction persistence, trace recording, ledger append, and notification.
- `listTransactions(principal)` — returns all transactions visible to the caller; customer results are restricted to transactions involving that user's accounts.
- `sanitizeNote(note)` — supplies a default note or trims the provided note.

The method has two major outcomes:
- **Risk hold:** stores a `HELD` transaction plus one `RiskFlag` per triggered rule; balances remain unchanged.
- **Automatic record:** locks both accounts, debits/credits, stores a `RECORDED` transaction, records trace events, and appends the ledger entry.

Duplicate `requestId` behavior is checked before risk evaluation or balance mutation. If the existing transaction belongs to the same user, its DTO is returned with `idempotentReplay=true`; reuse by a different user is forbidden.

#### `RiskEngineService`

Nested records:
- `TriggeredRule(RiskRule rule, int scoreImpact, String reason)` — one triggered rule and its explanation.
- `RiskEvaluation(int totalScore, List<TriggeredRule> triggeredRules)` — overall result; `isHeld()` returns true when the triggered-rule list is non-empty.

Methods:
- `evaluateTransfer(sender, receiver, amount)` — reads enabled rules and evaluates supported rule codes.
- `formatPkr(value)` — formats an amount for explanations.

Implemented rule codes:
- `AMOUNT_THRESHOLD`: triggers when amount is greater than configured threshold (fallback is PKR 100,000).
- `VELOCITY_CHECK`: counts recent transfers from the sender in a configured time window (fallback: 3 transfers / 5 minutes) and triggers when the count is at least the configured maximum.
- `FIRST_TIME_RECIPIENT`: checks whether a completed transfer previously existed between the accounts; triggers for a first-time recipient when amount is greater than configured threshold (fallback PKR 25,000).

The score is capped at 100. In the current implementation, `RiskEvaluation.isHeld()` is based on whether any rule triggered, not on a configurable score cutoff. Thus even one triggered rule causes a hold.

#### `ReviewService`

- `getHeldQueue()` — lists transactions with status `HELD`.
- `decide(transactionId, request, principal)` — ensures the transaction is held and has not already been reviewed; records the reviewer and decision.
  - `APPROVED`: locks sender and receiver in deterministic order, rechecks sender balance, moves funds, marks transaction `RECORDED`, stores review, records trace events, appends ledger entry, and notifies.
  - `REJECTED`: marks transaction `REJECTED`, stores review, records trace events, appends ledger entry, and leaves balances unchanged.

#### `TraceService`

- `recordEvent(tx, type, actorEmail, actorRole, details)` — serializes details to JSON, assigns the next sequence number for the transaction, and persists a `TraceEvent`.
- `findTrace(identifier, principal)` — resolves a transaction, enforces visibility, loads ordered trace events and any ledger entry, and returns `TraceResponse`.
- `toTransactionDto(tx, idempotentReplay)` — maps transaction, flags, and optional review to `TransactionDto`.
- `resolveTransaction(raw)` — resolves UUID input as trace ID, transaction ID, or request ID; non-UUID input is treated as transaction code.
- `enforceVisibility(tx, principal)` — customers may inspect only transactions where they own sender/receiver account or created the transaction; non-customer roles bypass this particular visibility check.

#### `LedgerService`

- `appendEntry(tx)` — locks the singleton `LedgerState`, increments entry index, builds canonical payload, calculates SHA-256 hash using previous hash, saves the `LedgerEntry`, and updates ledger state.
- `verifyChain()` — checks sequential indexes, previous-hash links, canonical payload against the current transaction record, and recomputed SHA-256 hashes.
- `listEntries()` — returns ledger entries in order.
- `buildCanonicalPayload(tx)` — creates a deterministic pipe-delimited representation of key transaction fields.
- `computeEntryHash(index, payload, recordedAt, previousHash)` — hashes the index, payload, millisecond timestamp, and previous hash.
- `sha256Hex(input)` — SHA-256 digest encoded as lowercase hexadecimal.
- `toDto(entry)` — maps an entry to `LedgerEntryDto`.

The genesis hash is 64 zero characters. Each entry commits to the preceding entry's hash, forming a linked sequence. This is a **centralized hash chain**, not a blockchain: there is no consensus protocol, peer replication, mining, or external immutable anchor.

**Subtle implementation detail to understand:** the canonical payload includes transaction status. A held transfer is not appended when initially held; on review, the final `RECORDED` or `REJECTED` status is included when the ledger entry is appended. Verification reconstructs the payload from the current transaction row. This detects mismatch between the current transaction and stored payload, but it does not by itself preserve a separately immutable snapshot of every intermediate state.

#### `KametiService`

- `getPrimaryCircle(currentUserId)` — dashboard summary: the user's oldest non-completed group (staff fall back to the oldest group).
- `getOverview(principal)` — own and joinable groups, pending approvals, group count, create eligibility and auto-pay threshold.
- `getCircle(circleId, principal)` — group detail; customers must be members.
- `createGroup(request, principal)` — enforces the one-group and 8-group limits, opens an escrow pool account owned by an admin user, and seats the creator first.
- `joinGroup(circleId, principal)` — checks capacity and limits; the last seat starts the group and collects cycle 1.
- `contribute(circleId, request, principal)` — manual payment or approval, idempotent on `requestId`; may trigger the payout.
- `processDueCycle(circleId)` — collects a cycle that has fallen due and retries any waiting payout.
- Internals: `collect` (auto-pay rule), `pay`, `settleIfComplete` (payout, then next cycle or completion), `record` (transaction, trace, ledger, notification), `lockAccounts`.

`KametiScheduler.collectDueContributions()` runs at startup and on a daily cron, processing each active group in its own transaction. See section 5.4 for the workflow. It should not be assumed to meet the legal, accounting, dispute or compliance requirements of a real financial product.

#### Other services

| Class | Methods / role |
|---|---|
| `DashboardService` | `getSummary(principal)` — aggregates dashboard figures for the current user/role. |
| `AdminService` | `listRiskRules`, `updateRiskRule`, `listUsers`, `updateUser`, `toRuleDto` — admin-facing user/rule management. |
| `NotificationAdapter` | `notifyStatus(tx, message)` — notification abstraction currently implemented as a demo adapter rather than a real delivery integration. |

### 2.4 Security package

| Class | Methods / responsibility |
|---|---|
| `JwtAuthFilter` | `doFilterInternal(request, response, chain)` — reads Bearer token, extracts email, loads user details, validates token, and populates Spring Security context. |
| `JwtService` | `generateToken(user)`, `getExpirationMs()`, `extractEmail(token)`, `isValid(token, userDetails)`, `parseClaims(token)` — creates and validates JWTs and extracts claims. |
| `NexusUserDetails` | Implements Spring Security `UserDetails`; exposes user ID/name/email/role and account-state flags/authorities. |
| `NexusUserDetailsService` | `loadUserByUsername(email)` — loads the application user for Spring Security. |
| `SecurityUtils` | `currentPrincipal()`, `currentUser()` — access helpers for the authenticated principal/current user. |
| `LoginRateLimiter` | `isBlocked(key)`, `recordFailure(key)`, `recordSuccess(key)`, `normalize(key)` — tracks failed attempts and temporary lockout in process memory. Nested `AttemptState` stores failure count and lockout expiry. |

### 2.5 Domain entities

Entities are JPA persistence models. Their getters/setters and constructors are omitted below unless they implement meaningful domain behavior.

| Entity | Meaning / notable behavior |
|---|---|
| `User` | Identity, email, password hash, role, status, 2FA-enabled flag, creation time. |
| `Role` | Role name and description. |
| `Account` | Owner, account number/label, balance, currency, status, version, creation time. `credit(amount)` and `debit(amount)` mutate balance subject to entity-level checks. |
| `Transaction` | Request/trace IDs, transaction code, sender/receiver, type, amount/currency, status, note, risk score, creator, timestamps. `setStatus(status, updatedAt)` changes lifecycle state. |
| `RiskRule` | Rule code/name/description, enabled state, threshold, velocity parameters, risk points, update time. |
| `RiskFlag` | One rule trigger attached to a transaction, with score impact, reason, timestamp. |
| `Review` | Reviewer, decision, notes, and decision timestamp for a held transaction. |
| `TraceEvent` | Ordered event sequence, event type, actor identity/role, JSON details, occurrence time. |
| `LedgerEntry` | Ledger index, transaction, canonical payload, previous/current hash, recorded time. |
| `LedgerState` | Singleton-like ledger cursor: last index and last hash. |
| `KametiCircle` | Circle metadata, target/monthly amounts, member count, collected amount, cycle number and label, due date, pool account, creator (unique), status (`FORMING`, `ACTIVE`, `COMPLETED`). `forming`, `openCycle`, `complete` and `addCollected` change state. |
| `KametiMember` | Circle/user association, display name, payout order/month, contribution status. `isNextPayout()` identifies the next payout member. |
| `KametiContribution` | Contribution linking circle, member, transaction, amount, cycle, and paid time. |

### 2.6 Enums

- `AccountStatus` — account lifecycle state.
- `ContributionStatus` — `DUE`, `PENDING_APPROVAL` or `PAID`.
- `ReviewDecision` — reviewer decision (`APPROVED` / `REJECTED`).
- `RoleName` — `CUSTOMER`, `REVIEWER`, `ADMIN`, `AUDITOR`.
- `TraceEventType` — transaction lifecycle/audit event categories.
- `TransactionStatus` — transaction lifecycle state, including `HELD`, `RECORDED`, and `REJECTED`.
- `TransactionType` — transaction category, including transfers, Kameti contributions and Kameti payouts.
- `UserStatus` — user lifecycle state.

### 2.7 DTOs

`AuthDtos` groups:
- `LoginRequest`
- `RegisterRequest`
- `ChangePasswordRequest`
- `UserProfileDto`
- `AuthResponse`

`BankingDtos` groups:
- `AccountDto`
- `RecipientDirectoryDto`
- `TransferRequest`
- `DepositWithdrawRequest`
- `RiskFlagDto`
- `ReviewDto`
- `TraceEventDto`
- `TransactionDto`
- `TraceResponse`
- `ReviewDecisionRequest`
- `LedgerEntryDto`
- `LedgerVerificationResponse`
- `RiskRuleDto`
- `UpdateRiskRuleRequest`
- `UpdateUserStatusRequest`
- `KametiMemberDto`
- `KametiCircleDto`
- `KametiContributeRequest`
- `KametiCreateRequest`
- `KametiGroupDto`
- `KametiDueDto`
- `KametiOverviewDto`
- `DashboardSummaryDto`

DTOs define the API contract and keep persistence entities separate from JSON request/response structures.

### 2.8 Repositories

Spring Data repository interfaces provide CRUD operations and project-specific queries.

- `UserRepository`
- `RoleRepository`
- `AccountRepository` — includes account lookup and pessimistic row-lock lookup (`findByIdForUpdate`).
- `TransactionRepository` — request-ID lookup, transaction/trace/code lookup, customer transaction listing, recent sender count, prior completed recipient check, and ordered account fetches.
- `RiskRuleRepository`
- `RiskFlagRepository`
- `ReviewRepository`
- `TraceEventRepository`
- `LedgerEntryRepository`
- `LedgerStateRepository` — singleton state row lock.
- `KametiCircleRepository`
- `KametiMemberRepository`
- `KametiContributionRepository`

Repository query details and lock annotations are authoritative in each interface.

### 2.9 Exception handling

- `NexusException` — application exception carrying an HTTP status.
- `GlobalExceptionHandler` — maps domain, validation, type mismatch, authorization, authentication, optimistic locking, integrity, and unexpected exceptions to API error responses. Its `build(status, message, fieldErrors)` helper creates the response shape.

## 3. Database design

The authoritative schema is `backend/src/main/resources/db/migration/V1__init_schema.sql`. It creates the tables and constraints corresponding to users/roles, accounts, transactions, risk rules/flags, reviews, trace events, ledger state/entries, and Kameti entities. `V2__kameti_groups.sql` adds `creator_id` and `current_cycle` to circles, a unique creator constraint (one group per user) and a unique (circle, user) membership constraint. The 8-group limit is enforced in the service while holding a lock on the user row.

Important persistence concepts:
- UUID identifiers are used for domain records.
- Monetary values use decimal types / Java `BigDecimal`, avoiding binary floating-point for money.
- Foreign keys express ownership and transaction relationships.
- Unique constraints support identities and request/ledger invariants.
- `@Version` on account state provides optimistic version tracking in addition to explicit pessimistic locks used for balance-changing operations.
- Flyway migration history controls schema changes.

## 4. Frontend implementation inventory

Root: `frontend/src`

### 4.1 App and routing

- `main.jsx` — React entry point; mounts the app and providers.
- `App.jsx` — wraps the application in `AuthProvider` and `BrowserRouter`; declares page routes and role-protected routes.
- `ProtectedRoute.jsx` — redirects unauthenticated users and blocks roles not allowed for a route.

### 4.2 Context

- `AuthContext.jsx`
  - `AuthProvider` — stores authentication/profile state and exposes login, register, logout, and profile refresh operations.
  - `useAuth()` — consumes authentication context.
- `ThemeContext.jsx`
  - `readInitialTheme()` — reads the saved theme preference.
  - `ThemeProvider` — owns theme state and persistence.
  - `toggleTheme()` — switches theme.
  - `useTheme()` — consumes theme context.

### 4.3 API client

`api/client.js` centralizes:
- token storage/retrieval;
- Bearer authorization header construction;
- HTTP request execution;
- response parsing and error handling;
- endpoint methods grouped under the exported `api` object.

This prevents each page from independently constructing fetch calls and auth headers.

### 4.4 Components

| Component | Responsibility |
|---|---|
| `Layout` | Shared application shell, navigation, search affordance, user/role presentation, and page content layout. |
| `StatusBadge` | Maps domain statuses to visual labels/styles. |
| `ThemeToggle` | Theme switch control. |
| `ProtectedRoute` | Authentication and role gate. |
| `SendMoneyModal` | Transfer form and submission interaction. |
| `DepositWithdrawModal` | Deposit/withdraw form and submission interaction. |
| `TransferParties` | Presents sender/receiver identities and transfer direction. |

### 4.5 Pages

| Page | Responsibility |
|---|---|
| `LoginPage` | Login/register UI and demo account shortcuts. |
| `HomePage` | Dashboard summary, account overview, and key activity. |
| `AccountsPage` | Account listing and account actions. |
| `TransactionsPage` | Transaction history, filtering, and transaction presentation. |
| `RiskReviewPage` | Held-transfer queue and reviewer decision flow. |
| `RiskRulesPage` | Risk rule inspection/configuration. |
| `TraceExplorerPage` | Search by transaction/trace identifier and display trace details. |
| `LedgerPage` | Ledger entry listing and chain verification result. |
| `KametiPage` | My groups, joinable groups, create form and pending approvals (`/kameti`). |
| `KametiGroupPage` | One group's cycle, members, payout order and payment (`/kameti/:circleId`). |
| `UsersPage` | Admin user listing/status controls. |
| `SettingsPage` | Password and 2FA-setting controls. |

### 4.6 Utilities and hooks

- `utils/format.js`
  - `formatPKR(value)` — formats a monetary value as PKR.
  - `formatDateTime(value)` — formats date/time.
  - `maskAccountNumber(value)` — masks account number for display.
  - `newUuid()` — creates a UUID used for client request identifiers.
- `utils/useContribute.js`
  - `useContribute(onDone)` — pays or approves a due from the primary account and signals `Layout` to refresh the pending-payment notice.

## 5. Key workflows in detail

### 5.1 Ordinary transfer

```text
Client creates requestId
        |
POST transfer
        |
Look up requestId
   | duplicate? ---- yes ---> return prior transaction (same creator only)
   |
   no
   v
Validate sender ownership, recipient, status, amount, balance
        |
Evaluate enabled risk rules
   | any trigger? ---- yes ---> save HELD transaction + RiskFlags
   |                              record trace events
   |                              balances unchanged
   |                              reviewer queue
   |
   no
   v
Lock both accounts in sorted UUID order
        |
Re-check sender balance
        |
Debit sender / credit receiver
        |
Save RECORDED transaction
        |
Trace events -> append hash-chain ledger -> notification adapter
        |
Return TransactionDto
```

### 5.2 Reviewer decision

```text
Load transaction and require HELD + not previously reviewed
        |
APPROVE ------------------------------ REJECT
   |                                     |
Lock both accounts                      Mark REJECTED
Re-check sender balance                 Store Review
Debit + credit                           Record trace
Mark RECORDED                            Append ledger
Store Review                             No balance changes
Record trace                             |
Append ledger                            v
   |                                  Return DTO
   v
Return DTO
```

### 5.3 Ledger chain

For entry `i`, the service hashes a canonical string containing:
- ledger index;
- canonical transaction payload;
- timestamp truncated to milliseconds;
- previous entry hash.

The first entry uses the all-zero genesis hash. The resulting current hash becomes the previous hash for the next entry.

Verification walks entries in order and checks:
1. index continuity;
2. previous-hash linkage;
3. equality between the stored canonical payload and a payload reconstructed from the transaction row;
4. equality between stored hash and recomputed SHA-256.

This is useful tamper-evidence within the database's trust boundary. If an attacker can rewrite all relevant rows and recompute the chain, the database alone cannot prove the historical values. An external checkpoint or independently controlled append-only log would strengthen the design.

### 5.4 Kameti cycle

```text
Create group (FORMING) -> members join -> last seat filled (ACTIVE, cycle 1)
        |
        v
Cycle due: for each DUE member
   balance >= 2 x sum of monthly amounts of their non-completed groups?
        | yes: debit member, credit pool -> PAID
        | no : PENDING_APPROVAL -> user approves (needs balance >= amount) -> PAID
        v
All PAID -> pool pays the member whose turn equals the cycle number
        |
        +-- turns remain: reset to DUE, due date + 1 month, wait for scheduler
        +-- last turn: COMPLETED
```

Lock order is user, circle, accounts (sorted by ID), then ledger. All accounts a step needs are locked before any ledger append. Joining the last seat and the first collection are one database transaction.

## 6. Concurrency, consistency, and money representation

- Money is represented using `BigDecimal` in Java and decimal columns in SQL.
- Account balance mutations occur inside transactional service methods.
- Pessimistic row locks serialize conflicting updates to the same accounts.
- Both accounts are locked in deterministic UUID order to reduce deadlock cycles.
- Account versioning provides an additional optimistic concurrency signal.
- A request ID is used as an idempotency key to make retries safer.

Potential engineering follow-ups:
- Ensure the database has a unique constraint on `request_id` and handle a concurrent duplicate-key race by reloading the winning transaction.
- Test simultaneous transfers in opposite directions.
- Verify all deposit/withdraw/Kameti/review flows use consistent lock and ledger policies.
- Consider integer minor units (e.g., paisa) or rigorously defined decimal scale/rounding rules at every boundary.
- Define explicit transaction isolation and retry behavior for deadlocks/serialization failures.

## 7. Security model and caveats

Implemented controls visible in source:
- BCrypt password hashing.
- JWT authentication and stateless sessions.
- Role-based endpoint/method restrictions.
- Customer ownership checks in transfer/account/trace operations.
- Configurable CORS allowlist.
- Security response headers and JSON 401/403 handling.
- Login failure counter and temporary lockout.
- Validation annotations on request DTOs.

Caveats:
- The rate limiter is in-memory; restart clears it and multiple instances do not share counters.
- The JWT secret and database password have development defaults in `application.yml`. Production configuration must override them; ideally fail startup when secrets are missing/weak.
- The 2FA toggle changes a flag; a real second factor is not implemented end-to-end in the supplied code.
- No external notification delivery is wired.
- A demo seed can create predictable demo data; disable it outside local demonstrations and inspect `DataSeeder`.
- The API is not connected to real banking rails and has no demonstrated regulatory/KYC/AML integration.
- The risk engine is deterministic rules, not machine learning or a complete fraud detection system.

## 8. Suggested tests and next design improvements

Current tests are described in [`TESTING.md`](../TESTING.md). A fuller suite should cover:

1. Authentication: valid/invalid credentials, disabled users, expired/invalid JWT, lockout expiry.
2. Authorization: customer cannot debit another user's account, inspect unrelated traces, or access admin/reviewer endpoints.
3. Transfers: successful transfer, invalid amount, same account, inactive account, insufficient funds, missing recipient.
4. Idempotency: same request ID repeated by same user; same ID by another user; concurrent duplicate submissions.
5. Risk: each rule boundary, disabled rule, multiple simultaneous flags, score cap, no balance movement for held transfer.
6. Reviews: approve/reject, repeated decision, insufficient balance at approval, concurrent review attempts.
7. Ledger: valid chain, modified payload, modified hash, broken previous link, missing/reordered index.
8. Concurrency: simultaneous withdrawals/transfers and opposite-direction transfers.
9. Kameti: create and join limits, last-seat race, auto-pay threshold boundary, approval, payout, completion, non-member access, duplicate request, concurrent contributions.
10. Frontend: route role gates, API error handling, form validation, token expiry/logout, loading and empty states.

Recommended architectural hardening:
- Use a shared/distributed rate limiter for multi-instance deployment.
- Store secrets only in environment/secret management and reject unsafe defaults in production profiles.
- Add integration tests against PostgreSQL (not only H2) for locking, migrations, and SQL behavior.
- Add external ledger checkpoints or immutable audit export.
- Model MFA as a real enrollment/challenge/verification state machine.
- Add idempotency race handling backed by a unique database constraint.
- Add structured logs, metrics, alerting, and operational audit controls.
- Introduce API versioning and OpenAPI documentation.
- Treat notification delivery as an outbox/event-driven integration if reliability becomes a requirement.

## 9. How to read this codebase

A productive reading order:

1. `frontend/src/App.jsx` — understand pages and role gates.
2. `frontend/src/api/client.js` and `AuthContext.jsx` — understand frontend/backend communication and identity state.
3. `backend/.../SecurityConfig.java` and `JwtAuthFilter.java` — understand request authentication.
4. `TransferController.java` — identify the HTTP entry point.
5. `TransferService.java` — follow the complete business workflow.
6. `RiskEngineService.java` — understand why a transfer is held.
7. `ReviewService.java` — follow human review and settlement.
8. `TraceService.java` — see how lifecycle events are recorded and exposed.
9. `LedgerService.java` — understand hash-chain append and verification.
10. `V1__init_schema.sql` and entity/repository classes — connect Java objects to persisted data.

For learning, trace one request from the UI click all the way to the SQL rows and back to the returned DTO. That gives a much stronger mental model than reading classes in alphabetical order.
