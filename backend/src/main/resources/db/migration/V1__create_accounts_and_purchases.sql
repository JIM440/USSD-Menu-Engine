CREATE TABLE accounts (
    id UUID PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    phone_number VARCHAR(20) NOT NULL UNIQUE,
    balance_xaf BIGINT NOT NULL DEFAULT 10000,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT accounts_balance_nonnegative
        CHECK (balance_xaf >= 0),

    CONSTRAINT accounts_phone_format
        CHECK (phone_number ~ '^\+2376[0-9]{8}$')
);

CREATE TABLE airtime_purchases (
    id UUID PRIMARY KEY,
    account_id UUID NOT NULL REFERENCES accounts(id),
    idempotency_key VARCHAR(160) NOT NULL UNIQUE,
    recipient_phone VARCHAR(20) NOT NULL,
    amount_xaf BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    balance_after_xaf BIGINT NOT NULL,
    response_text TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT purchases_amount_range
        CHECK (amount_xaf BETWEEN 100 AND 50000),

    CONSTRAINT purchases_balance_nonnegative
        CHECK (balance_after_xaf >= 0),

    CONSTRAINT purchases_status_valid
        CHECK (status IN ('SUCCEEDED', 'INSUFFICIENT_FUNDS')),

    CONSTRAINT purchases_recipient_format
        CHECK (recipient_phone ~ '^\+2376[0-9]{8}$')
);

CREATE INDEX purchases_account_created_idx
    ON airtime_purchases (account_id, created_at DESC);