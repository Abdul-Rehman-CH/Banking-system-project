-- NexusBank Core Relational Schema (V1)
-- Aligns with Proposal & Progress Update Figure 4 + Risk Rules + Kameti Circle

CREATE TABLE roles (
                       role_id     UUID PRIMARY KEY,
                       name        VARCHAR(32) NOT NULL UNIQUE,
                       description VARCHAR(255) NOT NULL
);

CREATE TABLE users (
                       user_id            UUID PRIMARY KEY,
                       full_name          VARCHAR(120) NOT NULL,
                       email              VARCHAR(160) NOT NULL UNIQUE,
                       password_hash      VARCHAR(255) NOT NULL,
                       role_id            UUID NOT NULL REFERENCES roles(role_id),
                       status             VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
                       two_factor_enabled BOOLEAN NOT NULL DEFAULT FALSE,
                       created_at         TIMESTAMP NOT NULL
);

CREATE TABLE accounts (
                          account_id     UUID PRIMARY KEY,
                          owner_id       UUID NOT NULL REFERENCES users(user_id),
                          account_number VARCHAR(32) NOT NULL UNIQUE,
                          account_label  VARCHAR(80) NOT NULL,
                          balance        NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
                          currency       VARCHAR(3) NOT NULL DEFAULT 'PKR',
                          status         VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
                          version        BIGINT NOT NULL DEFAULT 0,
                          created_at     TIMESTAMP NOT NULL,
                          CONSTRAINT chk_accounts_balance_non_negative CHECK (balance >= 0)
);

CREATE TABLE transactions (
                              transaction_id      UUID PRIMARY KEY,
                              request_id          UUID NOT NULL UNIQUE,
                              trace_id            UUID NOT NULL UNIQUE,
                              tx_code             VARCHAR(32) NOT NULL UNIQUE,
                              sender_account_id   UUID REFERENCES accounts(account_id),
                              receiver_account_id UUID REFERENCES accounts(account_id),
                              transaction_type    VARCHAR(32) NOT NULL,
                              amount              NUMERIC(19, 4) NOT NULL,
                              currency            VARCHAR(3) NOT NULL DEFAULT 'PKR',
                              status              VARCHAR(24) NOT NULL,
                              note                VARCHAR(255),
                              risk_score          INT NOT NULL DEFAULT 0,
                              created_by          UUID NOT NULL REFERENCES users(user_id),
                              created_at          TIMESTAMP NOT NULL,
                              updated_at          TIMESTAMP NOT NULL,
                              CONSTRAINT chk_transactions_amount_positive CHECK (amount > 0)
);

CREATE INDEX idx_transactions_sender ON transactions(sender_account_id, created_at);
CREATE INDEX idx_transactions_receiver ON transactions(receiver_account_id, created_at);
CREATE INDEX idx_transactions_status ON transactions(status);

CREATE TABLE risk_rules (
                            rule_id                 UUID PRIMARY KEY,
                            rule_code               VARCHAR(64) NOT NULL UNIQUE,
                            name                    VARCHAR(120) NOT NULL,
                            description             VARCHAR(400) NOT NULL,
                            enabled                 BOOLEAN NOT NULL DEFAULT TRUE,
                            threshold_amount        NUMERIC(19, 4),
                            velocity_count          INT,
                            velocity_window_minutes INT,
                            risk_points             INT NOT NULL,
                            updated_at              TIMESTAMP NOT NULL
);

CREATE TABLE risk_flags (
                            flag_id        UUID PRIMARY KEY,
                            transaction_id UUID NOT NULL REFERENCES transactions(transaction_id),
                            rule_id        UUID NOT NULL REFERENCES risk_rules(rule_id),
                            rule_code      VARCHAR(64) NOT NULL,
                            score_impact   INT NOT NULL,
                            reason         VARCHAR(500) NOT NULL,
                            created_at     TIMESTAMP NOT NULL
);

CREATE INDEX idx_risk_flags_tx ON risk_flags(transaction_id);

CREATE TABLE reviews (
                         review_id      UUID PRIMARY KEY,
                         transaction_id UUID NOT NULL UNIQUE REFERENCES transactions(transaction_id),
                         reviewer_id    UUID NOT NULL REFERENCES users(user_id),
                         decision       VARCHAR(24) NOT NULL,
                         notes          VARCHAR(1000) NOT NULL,
                         decided_at     TIMESTAMP NOT NULL
);

CREATE TABLE trace_events (
                              event_id       UUID PRIMARY KEY,
                              transaction_id UUID NOT NULL REFERENCES transactions(transaction_id),
                              sequence_no    INT NOT NULL,
                              event_type     VARCHAR(64) NOT NULL,
                              actor_email    VARCHAR(160) NOT NULL,
                              actor_role     VARCHAR(32) NOT NULL,
                              details_json   TEXT NOT NULL,
                              occurred_at    TIMESTAMP NOT NULL
);

CREATE INDEX idx_trace_events_tx ON trace_events(transaction_id, sequence_no);

CREATE TABLE ledger_state (
                              id               INT PRIMARY KEY,
                              last_entry_index BIGINT NOT NULL,
                              last_hash        VARCHAR(64) NOT NULL
);

INSERT INTO ledger_state (id, last_entry_index, last_hash)
VALUES (1, 0, '0000000000000000000000000000000000000000000000000000000000000000');

CREATE TABLE ledger_entries (
                                entry_id          UUID PRIMARY KEY,
                                entry_index       BIGINT NOT NULL UNIQUE,
                                transaction_id    UUID NOT NULL UNIQUE REFERENCES transactions(transaction_id),
                                canonical_payload TEXT NOT NULL,
                                previous_hash     VARCHAR(64) NOT NULL,
                                current_hash      VARCHAR(64) NOT NULL,
                                recorded_at       TIMESTAMP NOT NULL
);

CREATE INDEX idx_ledger_entries_idx ON ledger_entries(entry_index);

-- Kameti Circle (Community Rotating Savings Module)
CREATE TABLE kameti_circles (
                                circle_id           UUID PRIMARY KEY,
                                circle_code         VARCHAR(32) NOT NULL UNIQUE,
                                name                VARCHAR(120) NOT NULL,
                                target_amount       NUMERIC(19, 4) NOT NULL,
                                monthly_amount      NUMERIC(19, 4) NOT NULL,
                                total_members       INT NOT NULL,
                                collected_amount    NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
                                current_cycle_label VARCHAR(64) NOT NULL,
                                next_due_date       DATE NOT NULL,
                                pool_account_id     UUID NOT NULL REFERENCES accounts(account_id),
                                status              VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
                                created_at          TIMESTAMP NOT NULL
);

CREATE TABLE kameti_members (
                                member_id           UUID PRIMARY KEY,
                                circle_id           UUID NOT NULL REFERENCES kameti_circles(circle_id),
                                user_id             UUID REFERENCES users(user_id),
                                display_name        VARCHAR(120) NOT NULL,
                                initials            VARCHAR(8) NOT NULL,
                                payout_order        INT NOT NULL,
                                payout_month_label  VARCHAR(64) NOT NULL,
                                contribution_status VARCHAR(24) NOT NULL,
                                next_payout         BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE kameti_contributions (
                                      contribution_id UUID PRIMARY KEY,
                                      circle_id       UUID NOT NULL REFERENCES kameti_circles(circle_id),
                                      member_id       UUID NOT NULL REFERENCES kameti_members(member_id),
                                      transaction_id  UUID NOT NULL REFERENCES transactions(transaction_id),
                                      amount          NUMERIC(19, 4) NOT NULL,
                                      cycle_label     VARCHAR(64) NOT NULL,
                                      paid_at         TIMESTAMP NOT NULL
);