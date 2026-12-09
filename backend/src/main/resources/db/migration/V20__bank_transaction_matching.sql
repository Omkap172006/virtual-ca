-- Stage 10C: Bank Transaction Matching Engine

ALTER TABLE journal_entry
    ADD CONSTRAINT uq_je_org_id UNIQUE (organization_id, id);

ALTER TABLE journal_entry_line
    ADD CONSTRAINT uq_jel_je_id UNIQUE (journal_entry_id, id);

CREATE TABLE IF NOT EXISTS bank_transaction_match (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL,
    bank_account_id UUID NOT NULL,
    bank_statement_transaction_id UUID NOT NULL,
    journal_entry_id UUID NOT NULL,
    journal_entry_line_id UUID NOT NULL,
    matched_amount NUMERIC(19, 4) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    match_source VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
    notes VARCHAR(500),
    created_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    reversed_by UUID,
    reversed_at TIMESTAMP WITH TIME ZONE,
    reversal_reason VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_btm_bank_account_org FOREIGN KEY (organization_id, bank_account_id)
        REFERENCES bank_account(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_btm_stmt_tx_org FOREIGN KEY (organization_id, bank_statement_transaction_id)
        REFERENCES bank_statement_transaction(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_btm_je_org FOREIGN KEY (organization_id, journal_entry_id)
        REFERENCES journal_entry(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_btm_jel_je FOREIGN KEY (journal_entry_id, journal_entry_line_id)
        REFERENCES journal_entry_line(journal_entry_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_btm_amount CHECK (matched_amount > 0),
    CONSTRAINT chk_btm_status CHECK (status IN ('ACTIVE', 'REVERSED')),
    CONSTRAINT chk_btm_source CHECK (match_source IN ('MANUAL', 'SUGGESTED')),
    CONSTRAINT chk_btm_reversal_fields CHECK (
        (status = 'ACTIVE' AND reversed_at IS NULL AND reversed_by IS NULL)
        OR (status = 'REVERSED' AND reversed_at IS NOT NULL)
    )
);

CREATE INDEX IF NOT EXISTS idx_btm_org_tx_status
    ON bank_transaction_match (organization_id, bank_statement_transaction_id, status);

CREATE INDEX IF NOT EXISTS idx_btm_org_jel_status
    ON bank_transaction_match (organization_id, journal_entry_line_id, status);

CREATE INDEX IF NOT EXISTS idx_btm_org_acc_status
    ON bank_transaction_match (organization_id, bank_account_id, status);

CREATE INDEX IF NOT EXISTS idx_btm_org_je
    ON bank_transaction_match (organization_id, journal_entry_id);
