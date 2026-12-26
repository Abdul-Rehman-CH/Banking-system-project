# NexusBank

NexusBank is a full-stack banking-system **prototype** focused on secure transaction processing, explainable risk checks, transaction traceability, and a tamper-evident hash-chain ledger.

It combines a React/Vite web interface with a Java 21 / Spring Boot REST API and PostgreSQL persistence. The application also includes a simulated *Kameti* (rotating savings circle) feature.

> **Important:** This is an educational/demo project, not production banking software. It does not connect to real banks, payment networks, card processors, identity providers, or notification gateways. The risk engine is rule-based, the ledger is an application-level hash chain (not a distributed blockchain), and the two-factor setting should not be interpreted as proof of a complete MFA flow.

## Main capabilities

- User registration and login with JWT-based stateless authentication.
- Role-aware UI and API access (`CUSTOMER`, `REVIEWER`, `ADMIN`, `AUDITOR`).
- Account listing, recipient lookup, deposits, withdrawals, and account-to-account transfers.
- Duplicate request protection using a client-supplied request ID.
- Rule-based transfer risk evaluation:
  - amount threshold;
  - recent transfer velocity;
  - first-time recipient above a configured amount.
- Held transfers that do not move funds until a reviewer approves them; rejected transfers leave balances unchanged.
- Per-transaction trace events and risk flags with human-readable reasons.
- SHA-256 hash-chain ledger with a verification operation.
- Admin controls for users and risk rules.
- Kameti circle member/contribution demonstration.
- Dashboard, transaction history, trace explorer, ledger verification, settings, and theme switching.

## Architecture

```text
React 18 + React Router + Vite
        |
        | HTTP / JSON, Authorization: Bearer <JWT>
        v
Spring Boot REST API (port 8080)
  Controllers -> Services -> Spring Data JPA repositories
                     |                 |
                     |                 v
                     |             PostgreSQL
                     |
                     +-> Risk engine
                     +-> Trace event recorder
                     +-> SHA-256 ledger
                     +-> Notification adapter (demo/logging)
```

The frontend is a separate application under `frontend/`; the backend is under `backend/`.

### Backend layers

| Layer | Responsibility |
|---|---|
| `controller` | HTTP endpoints, request binding, validation entry points |
| `service` | Banking use cases and transaction orchestration |
| `domain/entity` | JPA-persisted business objects |
| `domain/enums` | Fixed domain states and categories |
| `repository` | Database access through Spring Data JPA |
| `dto` | API request/response shapes |
| `security` | JWT processing, user details, rate limiter, current-user helpers |
| `config` | Spring Security setup and demo data seeding |
| `exception` | Consistent API error mapping |

## Requirements

- Java 21
- Maven (or use the Maven wrapper if one is added; this repository currently does not include `mvnw`)
- Node.js and npm
- PostgreSQL

## Local setup

### 1. Create a PostgreSQL database and application user

For example, from `psql` as a database administrator:

```sql
CREATE USER nexusbank_app WITH PASSWORD 'replace-this-local-password';
CREATE DATABASE nexusbank OWNER nexusbank_app;
```

Use your own local password. Do not use the example or repository defaults in a deployed environment.

### 2. Configure backend environment

The backend reads configuration from `backend/src/main/resources/application.yml`. Environment variables override the defaults:

| Variable | Purpose | Default |
|---|---|---|
| `DB_URL` | JDBC URL | `jdbc:postgresql://localhost:5432/nexusbank` |
| `DB_USERNAME` | Database username | `nexusbank_app` |
| `DB_PASSWORD` | Database password | local-development placeholder |
| `JWT_SECRET` | JWT signing secret | local-development placeholder |
| `JWT_EXPIRATION_MS` | Token lifetime in milliseconds | `3600000` |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed frontend origins | `http://localhost:3000,http://localhost:5173` |
| `DEMO_SEED_ENABLED` | Whether demo data seeding is enabled | `true` |

Set a strong, unique `JWT_SECRET` (at least 256 bits for the configured HMAC algorithm) and a private database password before running outside a disposable local environment. Keep secrets out of source control.

### 3. Start the backend

```bash
cd backend
mvn spring-boot:run
```

The API listens on `http://localhost:8080`. Flyway applies the SQL migration in `src/main/resources/db/migration/`; Hibernate is configured to validate the schema rather than create it automatically.

Health endpoint:

```text
GET http://localhost:8080/api/health
```

### 4. Start the frontend

In another terminal:

```bash
cd frontend
npm install
npm run dev
```

Vite normally serves the frontend at `http://localhost:5173`. The backend CORS configuration includes that origin by default.

Production frontend build:

```bash
npm run build
npm run preview
```

## API surface

The controllers expose the following route groups (see each controller for exact HTTP methods, request DTOs, and role annotations):

| Controller | Base route / purpose |
|---|---|
| `AuthController` | `/api/auth` — login, registration, current profile, password change, 2FA setting |
| `AccountController` | `/api/accounts` — accounts, recipients, deposit, withdrawal |
| `TransferController` | `/api/transfers` — submit transfer and list transactions |
| `DashboardController` | `/api/dashboard` — dashboard summary |
| `RiskReviewController` | `/api/risk-review` — held-transfer queue |
| `AdminController` | `/api/admin` — risk-rule and user administration |
| `TraceController` | `/api/trace` — inspect a transaction by identifier |
| `LedgerController` | `/api/ledger` — list entries and verify chain |
| `KametiController` | `/api/kameti` — circle/contribution flow |
| `HealthController` | `/api/health` — health check |

All routes other than login, registration, and the health endpoints require authentication. Some operations also require specific roles. Consult `SecurityConfig`, controller annotations, and frontend `ProtectedRoute` declarations for the actual authorization rules.

## Transfer lifecycle

1. The frontend creates a unique request ID and submits sender account, recipient account number, amount, and optional note.
2. The backend checks whether the request ID was already processed. A replay by the same user returns the existing transaction rather than processing it again; another user cannot reuse it.
3. The backend validates account ownership, account status, distinct sender/receiver, positive amount, and available balance.
4. The risk engine evaluates enabled rules before any balance mutation.
5. If a rule triggers, a `HELD` transaction and risk flags are stored. No funds are moved. A reviewer can approve or reject it.
6. If no rule triggers, the backend locks both accounts in deterministic UUID order, debits the sender, credits the receiver, and stores a `RECORDED` transaction.
7. Trace events are appended, and eligible final transactions are added to the hash-chain ledger.
8. The API returns a transaction DTO for the UI.

The precise implementation is in `TransferService`, `RiskEngineService`, `ReviewService`, `TraceService`, and `LedgerService`.

## Security notes and known limitations

- Passwords are encoded with BCrypt (strength 12).
- API authentication uses signed JWTs and stateless Spring Security.
- CORS origins are configurable; avoid wildcard origins for authenticated applications.
- Login throttling uses an in-memory `ConcurrentHashMap`. It is local to one application process and is not a distributed rate limiter.
- The `twoFactorEnabled` field and toggle endpoint exist, but the repository does not demonstrate a complete second-factor challenge/delivery/verification lifecycle. Do not describe this as fully implemented MFA.
- The notification adapter is a placeholder/demo adapter, not an SMS/email/push delivery integration.
- The hash chain can reveal many forms of accidental or unauthorized data alteration when verified, but a database administrator able to rewrite the entire chain can recompute it. Stronger audit guarantees require externally anchored checkpoints, append-only permissions, independent monitoring, and operational controls.
- Risk rules are simple heuristics, not a trained fraud-detection model. They can produce false positives and false negatives.
- Demo seed data is enabled by default. Review `DataSeeder` and disable it where appropriate.
- No automated test source files were present in the supplied archive. Add unit, integration, authorization, concurrency, and migration tests before relying on the system.

## Project documentation

- [`impl.md`](impl.md) — class/function inventory, architecture, transaction flows, and design decisions.

## License

No license file was included in the supplied project archive. Add a license before redistributing the project.
