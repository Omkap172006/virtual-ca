-- Stage 10B: Bank Statement CSV Import & Transaction Register

CREATE TABLE IF NOT EXISTS bank_statement_import (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL,
    bank_account_id UUID NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    source_format VARCHAR(20) NOT NULL DEFAULT 'CSV',
    status VARCHAR(30) NOT NULL,
    total_rows INTEGER NOT NULL DEFAULT 0,
    accepted_rows INTEGER NOT NULL DEFAULT 0,
    rejected_rows INTEGER NOT NULL DEFAULT 0,
    duplicate_rows INTEGER NOT NULL DEFAULT 0,
    statement_from_date DATE,
    statement_to_date DATE,
    content_sha256 VARCHAR(64),
    imported_by UUID,
    imported_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_bank_import_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_bank_import_account_org FOREIGN KEY (organization_id, bank_account_id)
        REFERENCES bank_account(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_bank_import_status CHECK (status IN ('PREVIEWED', 'COMPLETED', 'COMPLETED_WITH_ERRORS', 'FAILED')),
    CONSTRAINT chk_bank_import_counts CHECK (total_rows >= 0 AND accepted_rows >= 0 AND rejected_rows >= 0 AND duplicate_rows >= 0)
);

CREATE INDEX IF NOT EXISTS idx_bank_import_org_acc_ts
    ON bank_statement_import (organization_id, bank_account_id, imported_at DESC);

CREATE TABLE IF NOT EXISTS bank_statement_transaction (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL,
    bank_account_id UUID NOT NULL,
    import_batch_id UUID NOT NULL,
    row_number INTEGER NOT NULL,
    transaction_date DATE NOT NULL,
    value_date DATE,
    description VARCHAR(500) NOT NULL,
    reference_number VARCHAR(120),
    direction VARCHAR(10) NOT NULL,
    amount NUMERIC(19, 4) NOT NULL,
    running_balance NUMERIC(19, 4),
    matched_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    dedup_hash VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'UNMATCHED',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_bank_tx_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_bank_tx_org_acc_hash UNIQUE (organization_id, bank_account_id, dedup_hash),
    CONSTRAINT fk_bank_tx_account_org FOREIGN KEY (organization_id, bank_account_id)
        REFERENCES bank_account(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_bank_tx_import_org FOREIGN KEY (organization_id, import_batch_id)
        REFERENCES bank_statement_import(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_bank_tx_direction CHECK (direction IN ('CREDIT', 'DEBIT')),
    CONSTRAINT chk_bank_tx_amount CHECK (amount > 0 AND matched_amount >= 0 AND matched_amount <= amount),
    CONSTRAINT chk_bank_tx_status CHECK (status IN ('UNMATCHED', 'PARTIAL', 'MATCHED', 'IGNORED'))
);

CREATE INDEX IF NOT EXISTS idx_bank_tx_org_acc_date
    ON bank_statement_transaction (organization_id, bank_account_id, transaction_date DESC);

CREATE INDEX IF NOT EXISTS idx_bank_tx_org_date
    ON bank_statement_transaction (organization_id, transaction_date DESC);

CREATE INDEX IF NOT EXISTS idx_bank_tx_org_batch
    ON bank_statement_transaction (organization_id, import_batch_id);

CREATE INDEX IF NOT EXISTS idx_bank_tx_org_ref
    ON bank_statement_transaction (organization_id, reference_number);
