-- Stage 10E: Bank-Originated Accounting Adjustments

CREATE TABLE IF NOT EXISTS bank_adjustment (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL,
    bank_account_id UUID NOT NULL,
    bank_statement_transaction_id UUID,
    voucher_id UUID NOT NULL,
    journal_entry_id UUID NOT NULL,
    category VARCHAR(30) NOT NULL,
    direction VARCHAR(10) NOT NULL,
    counterpart_account_id UUID NOT NULL,
    transaction_date DATE NOT NULL,
    amount NUMERIC(19, 4) NOT NULL,
    narration VARCHAR(500) NOT NULL,
    reference_number VARCHAR(120),
    idempotency_key VARCHAR(120),
    status VARCHAR(20) NOT NULL DEFAULT 'POSTED',
    created_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    reversed_by UUID,
    reversed_at TIMESTAMP WITH TIME ZONE,
    reversal_reason VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_ba_bank_account_org FOREIGN KEY (organization_id, bank_account_id)
        REFERENCES bank_account(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_ba_stmt_tx_org FOREIGN KEY (organization_id, bank_statement_transaction_id)
        REFERENCES bank_statement_transaction(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_ba_voucher_org FOREIGN KEY (organization_id, voucher_id)
        REFERENCES accounting_voucher(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_ba_je_org FOREIGN KEY (organization_id, journal_entry_id)
        REFERENCES journal_entry(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_ba_counterpart_org FOREIGN KEY (organization_id, counterpart_account_id)
        REFERENCES chart_of_accounts(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT uq_ba_org_idempotency UNIQUE (organization_id, idempotency_key),
    CONSTRAINT chk_ba_category CHECK (category IN ('BANK_CHARGE', 'BANK_INTEREST', 'OTHER_DEBIT', 'OTHER_CREDIT')),
    CONSTRAINT chk_ba_direction CHECK (direction IN ('DEBIT', 'CREDIT')),
    CONSTRAINT chk_ba_amount CHECK (amount > 0),
    CONSTRAINT chk_ba_status CHECK (status IN ('POSTED', 'REVERSED')),
    CONSTRAINT chk_ba_reversal_fields CHECK (
        (status = 'POSTED' AND reversed_at IS NULL AND reversed_by IS NULL)
        OR (status = 'REVERSED' AND reversed_at IS NOT NULL)
    )
);

CREATE INDEX IF NOT EXISTS idx_ba_org_acc_date
    ON bank_adjustment (organization_id, bank_account_id, transaction_date DESC, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_ba_org_tx_status
    ON bank_adjustment (organization_id, bank_statement_transaction_id, status);

CREATE INDEX IF NOT EXISTS idx_ba_org_voucher
    ON bank_adjustment (organization_id, voucher_id);
