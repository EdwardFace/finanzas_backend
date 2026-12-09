-- ============================================================
-- Migration: V1__init_schema.sql
-- Description: Initial schema for finanzas system
-- ============================================================

-- Extension for UUID
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- ============================================================
-- TABLE: users
-- ============================================================
CREATE TABLE users (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(100) NOT NULL,
    email           VARCHAR(255) NOT NULL,
    password        VARCHAR(255) NOT NULL,
    avatar          VARCHAR(500),
    is_active       BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_users_email ON users (LOWER(email));

-- ============================================================
-- TABLE: user_configs
-- ============================================================
CREATE TABLE user_configs (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL UNIQUE,
    currency        VARCHAR(3)  NOT NULL DEFAULT 'CLP',
    language        VARCHAR(10) NOT NULL DEFAULT 'es',
    timezone        VARCHAR(50) NOT NULL DEFAULT 'America/Santiago',
    preferences     JSONB       NOT NULL DEFAULT '{}',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_user_configs_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE
);

-- ============================================================
-- TABLE: accounts
-- ============================================================
CREATE TABLE accounts (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL,
    name            VARCHAR(50) NOT NULL,
    type            VARCHAR(20) NOT NULL,
    balance         DECIMAL(15,2) NOT NULL DEFAULT 0,
    currency        VARCHAR(3)  NOT NULL DEFAULT 'CLP',
    color           VARCHAR(7),
    icon            VARCHAR(50),
    is_active       BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_accounts_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_account_type CHECK (
        type IN ('CHECKING', 'VIEW', 'SAVINGS', 'CREDIT_CARD', 'CASH', 'OTHER')
    )
);

-- ============================================================
-- TABLE: categories
-- ============================================================
CREATE TABLE categories (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID,
    name            VARCHAR(50) NOT NULL,
    type            VARCHAR(10) NOT NULL,
    icon            VARCHAR(50),
    color           VARCHAR(7),
    is_default      BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_categories_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_category_type CHECK (
        type IN ('INCOME', 'EXPENSE')
    )
);

-- Partial unique indexes for system vs user categories
CREATE UNIQUE INDEX uq_categories_user
    ON categories (user_id, name, type)
    WHERE user_id IS NOT NULL;

CREATE UNIQUE INDEX uq_categories_system
    ON categories (name, type)
    WHERE user_id IS NULL;

-- ============================================================
-- TABLE: transactions
-- ============================================================
CREATE TABLE transactions (
    id                      UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 UUID        NOT NULL,
    account_id              UUID        NOT NULL,
    category_id             UUID,
    type                    VARCHAR(10) NOT NULL,
    amount                  DECIMAL(15,2) NOT NULL,
    currency                VARCHAR(3)  NOT NULL DEFAULT 'CLP',
    date                    DATE        NOT NULL,
    description             VARCHAR(500),
    receipt_url             VARCHAR(500),
    transfer_to_account_id  UUID,
    is_reversal             BOOLEAN     NOT NULL DEFAULT FALSE,
    reversed_transaction_id UUID,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_transactions_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_transactions_account FOREIGN KEY (account_id)
        REFERENCES accounts(id) ON DELETE RESTRICT,
    CONSTRAINT fk_transactions_category FOREIGN KEY (category_id)
        REFERENCES categories(id) ON DELETE RESTRICT,
    CONSTRAINT fk_transactions_transfer_to FOREIGN KEY (transfer_to_account_id)
        REFERENCES accounts(id) ON DELETE RESTRICT,
    CONSTRAINT fk_transactions_reversal FOREIGN KEY (reversed_transaction_id)
        REFERENCES transactions(id) ON DELETE SET NULL,
    CONSTRAINT ck_transaction_type CHECK (
        type IN ('INCOME', 'EXPENSE', 'TRANSFER')
    ),
    CONSTRAINT ck_transaction_amount CHECK (amount > 0),
    CONSTRAINT ck_transfer_has_destination CHECK (
        type != 'TRANSFER' OR transfer_to_account_id IS NOT NULL
    ),
    CONSTRAINT ck_transfer_different_accounts CHECK (
        type != 'TRANSFER' OR account_id != transfer_to_account_id
    )
);

-- ============================================================
-- TABLE: tags
-- ============================================================
CREATE TABLE tags (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL,
    name            VARCHAR(30) NOT NULL,
    color           VARCHAR(7),
    CONSTRAINT fk_tags_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_tags_user_name UNIQUE (user_id, name)
);

-- ============================================================
-- TABLE: transaction_tags (join)
-- ============================================================
CREATE TABLE transaction_tags (
    transaction_id  UUID NOT NULL,
    tag_id          UUID NOT NULL,
    PRIMARY KEY (transaction_id, tag_id),
    CONSTRAINT fk_tt_transaction FOREIGN KEY (transaction_id)
        REFERENCES transactions(id) ON DELETE CASCADE,
    CONSTRAINT fk_tt_tag FOREIGN KEY (tag_id)
        REFERENCES tags(id) ON DELETE CASCADE
);

-- ============================================================
-- TABLE: budgets
-- ============================================================
CREATE TABLE budgets (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL,
    category_id     UUID        NOT NULL,
    amount          DECIMAL(15,2) NOT NULL,
    month           INTEGER     NOT NULL,
    year            INTEGER     NOT NULL,
    alert_percent   INTEGER     NOT NULL DEFAULT 80,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_budgets_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_budgets_category FOREIGN KEY (category_id)
        REFERENCES categories(id) ON DELETE CASCADE,
    CONSTRAINT ck_budget_amount CHECK (amount > 0),
    CONSTRAINT ck_budget_month CHECK (month BETWEEN 1 AND 12),
    CONSTRAINT ck_budget_alert CHECK (alert_percent BETWEEN 1 AND 100),
    CONSTRAINT uq_budget_period UNIQUE (user_id, category_id, month, year)
);

-- ============================================================
-- TABLE: saving_goals
-- ============================================================
CREATE TABLE saving_goals (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL,
    name            VARCHAR(100) NOT NULL,
    target_amount   DECIMAL(15,2) NOT NULL,
    current_amount  DECIMAL(15,2) NOT NULL DEFAULT 0,
    deadline        DATE,
    color           VARCHAR(7),
    icon            VARCHAR(50),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_saving_goals_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_saving_target CHECK (target_amount > 0),
    CONSTRAINT ck_saving_current CHECK (current_amount >= 0),
    CONSTRAINT ck_saving_progress CHECK (current_amount <= target_amount)
);

-- ============================================================
-- TABLE: password_reset_tokens
-- ============================================================
CREATE TABLE password_reset_tokens (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL,
    token           VARCHAR(255) NOT NULL,
    expires_at      TIMESTAMPTZ NOT NULL,
    used_at         TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_reset_tokens_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uq_reset_token ON password_reset_tokens (token);

-- ============================================================
-- TABLE: refresh_tokens
-- ============================================================
CREATE TABLE refresh_tokens (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL,
    token           VARCHAR(255) NOT NULL,
    expires_at      TIMESTAMPTZ NOT NULL,
    revoked         BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uq_refresh_token ON refresh_tokens (token);

-- ============================================================
-- PERFORMANCE INDEXES
-- ============================================================

-- Accounts
CREATE INDEX idx_accounts_user_active ON accounts (user_id, is_active);
CREATE INDEX idx_accounts_user_type ON accounts (user_id, type);

-- Categories
CREATE INDEX idx_categories_user_type ON categories (user_id, type);

-- Transactions (most queried)
CREATE INDEX idx_transactions_user_date ON transactions (user_id, date DESC);
CREATE INDEX idx_transactions_user_account ON transactions (user_id, account_id);
CREATE INDEX idx_transactions_user_category ON transactions (user_id, category_id);
CREATE INDEX idx_transactions_user_type ON transactions (user_id, type);
CREATE INDEX idx_transactions_date_filter ON transactions (date, user_id);

-- Transaction Tags
CREATE INDEX idx_transaction_tags_tag ON transaction_tags (tag_id);

-- Budgets
CREATE INDEX idx_budgets_user_period ON budgets (user_id, year, month);

-- Saving Goals
CREATE INDEX idx_saving_goals_user ON saving_goals (user_id);

-- Tokens
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);
CREATE INDEX idx_reset_tokens_user ON password_reset_tokens (user_id);

-- ============================================================
-- FUNCTION: auto-update updated_at
-- ============================================================
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Triggers
CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER trg_accounts_updated_at
    BEFORE UPDATE ON accounts
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER trg_budgets_updated_at
    BEFORE UPDATE ON budgets
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER trg_saving_goals_updated_at
    BEFORE UPDATE ON saving_goals
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();
