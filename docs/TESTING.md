# Testing

## What is here

| Suite | Location | Count | Needs |
|---|---|---|---|
| Backend unit tests (`*Test.java`) | `backend/src/test/java` | 26 | Java 21, Maven |
| Backend integration tests (`*IT.java`) | `backend/src/test/java/.../integration` | 14 | Java 21, Maven |
| Frontend tests | `frontend/src/__tests__` | 7 | Node.js 20+, npm |

Unit tests check one class at a time with fake or mocked repositories. Integration tests start the whole Spring Boot application and call the REST API, using an in-memory H2 database, so PostgreSQL is not required.

## Running the tests

Backend:

```bash
cd backend
mvn test                        # unit tests only (fast)
mvn verify                      # unit and integration tests
mvn test -Dtest=KametiServiceTest
mvn verify -Dit.test=KametiIT   # one integration class (unit tests run first)
```

Frontend:

```bash
cd frontend
npm ci
npm test                 # run once
npm run test:watch       # rerun on file changes
```

Reports for failed backend tests are in `backend/target/surefire-reports` (unit) and `backend/target/failsafe-reports` (integration).

### Integration tests against PostgreSQL

Use an empty, disposable database, because the tests write data into it.

```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/nexusbank_test
export SPRING_DATASOURCE_USERNAME=nexusbank_app
export SPRING_DATASOURCE_PASSWORD=your-local-password
export SPRING_DATASOURCE_DRIVER_CLASS_NAME=org.postgresql.Driver
export SPRING_JPA_HIBERNATE_DDL_AUTO=validate
mvn verify
```

## Continuous integration

`.github/workflows/ci.yml` runs on every push and pull request: the backend suites on both H2 and PostgreSQL, then the frontend tests and build. Results are under the repository's **Actions** tab, which is the up-to-date record of what passes.

## Recorded results

Manual run on 2026-12-27.

| Suite | Result | How it was run |
|---|---|---|
| Frontend | **7 of 7 passed** | Vitest 3.2, `npm test` |
| Backend unit | **26 of 26 passed** | JUnit 5.10, **with stand-ins for Spring and JPA**, not through Maven (Mockito 2.23) |
| Backend integration | **Not run yet** (14 tests) | Spring dependencies could not be downloaded |

The backend results are provisional until `mvn verify` or CI has passed.

### Passed

**KametiServiceTest**

- A user can create only one group
- A user can be in at most 8 groups
- Joining twice and joining a full group are rejected
- Auto-pays at exactly 2x the combined dues
- Below 2x the due is left pending and nothing is debited
- The threshold counts every group the user is in
- Approval pays the pool out and opens the next cycle
- A replayed request ID does not charge twice
- The scheduler collects nothing before the due date
- The group completes after every member has had a turn
- Non-members cannot see a group, and members pay only from their own account

**RiskEngineServiceTest**

- Amount at threshold passes
- Amount above threshold is held
- Disabled rule is ignored
- Velocity holds once the limit is reached
- Known recipient is not flagged as first time
- Score is capped at100

**LedgerServiceTest**

- Empty ledger is valid
- Entries are chained to the previous hash
- Changing arecorded transaction is detected
- Removing an entry is detected

**LoginRateLimiterTest**

- Blocks after the maximum number of failures
- Ignores case and spaces
- Success resets the count

**AccountTest**

- Credit and debit change the balance
- Cannot go negative

**format.test.js**

- Formats money with two decimals
- Shows only the last four digits of an account number
- Creates unique request IDs

**KametiPage.test.jsx**

- Lets the user approve a pending payment from an active account
- Joins an open group
- Disables joining at the group limit
- Hides the create form once the user has created a group

### Written but not yet run

**SecurityIT**

- Health is public
- Protected routes need atoken
- Customer cannot read the ledger
- Weak password is rejected
- Wrong password is rejected

**TransferIT**

- Small transfer moves money once even if repeated
- Held transfer settles only after review
- Cannot send from someone elses account
- Ledger stays valid after transfers

**KametiIT**

- Full group auto pays and pays out the first member
- Low balance needs approval
- Second group by the same creator is rejected
- Outsiders cannot see members
- Two users racing for the last seat only one wins

## Not covered

- Deposits, withdrawals, the admin screens and JWT expiry have no dedicated tests.
- The Kameti scheduler's cron trigger is not tested; the service method it calls is.
- There are no browser end-to-end tests.
