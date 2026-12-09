-- Stage 10D: Bank Reconciliation Statement (BRS) Engine

CREATE TABLE IF NOT EXISTS bank_reconciliation (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL,
    bank_account_id UUID NOT NULL,
    as_of_date DATE NOT NULL,
    statement_opening_balance NUMERIC(19, 4),
    statement_closing_balance NUMERIC(19, 4) NOT NULL,
    book_balance NUMERIC(19, 4) NOT NULL,
    deposits_in_transit NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    outstanding_payments NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    unrecorded_statement_credits NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    unrecorded_statement_debits NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    adjusted_statement_balance NUMERIC(19, 4) NOT NULL,
    adjusted_book_balance NUMERIC(19, 4) NOT NULL,
    difference_amount NUMERIC(19, 4) NOT NULL,
    matched_amount_total NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    notes VARCHAR(500),
    discrepancy_reason VARCHAR(500),
    snapshot_fingerprint VARCHAR(64) NOT NULL,
    created_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    finalized_by UUID,
    finalized_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_br_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_br_bank_account_org FOREIGN KEY (organization_id, bank_account_id)
        REFERENCES bank_account(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_br_status CHECK (status IN ('DRAFT', 'FINALIZED')),
    CONSTRAINT chk_br_non_neg CHECK (
        deposits_in_transit >= 0
        AND outstanding_payments >= 0
        AND unrecorded_statement_credits >= 0
        AND unrecorded_statement_debits >= 0
        AND matched_amount_total >= 0
    ),
    CONSTRAINT chk_br_finalized_fields CHECK (
        (status = 'DRAFT' AND finalized_at IS NULL AND finalized_by IS NULL)
        OR (status = 'FINALIZED' AND finalized_at IS NOT NULL)
    )
);

CREATE INDEX IF NOT EXISTS idx_br_org_acc_date
    ON bank_reconciliation (organization_id, bank_account_id, as_of_date DESC, created_at DESC);

CREATE TABLE IF NOT EXISTS bank_reconciliation_item (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL,
    reconciliation_id UUID NOT NULL,
    classification VARCHAR(40) NOT NULL,
    bank_statement_transaction_id UUID,
    journal_entry_id UUID,
    journal_entry_line_id UUID,
    item_date DATE NOT NULL,
    direction VARCHAR(10) NOT NULL,
    original_amount NUMERIC(19, 4) NOT NULL,
    reconciled_amount NUMERIC(19, 4) NOT NULL,
    reference_number VARCHAR(120),
    description VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_bri_reconciliation_org FOREIGN KEY (organization_id, reconciliation_id)
        REFERENCES bank_reconciliation(organization_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_bri_stmt_tx_org FOREIGN KEY (organization_id, bank_statement_transaction_id)
        REFERENCES bank_statement_transaction(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_bri_je_org FOREIGN KEY (organization_id, journal_entry_id)
        REFERENCES journal_entry(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_bri_jel_je FOREIGN KEY (journal_entry_id, journal_entry_line_id)
        REFERENCES journal_entry_line(journal_entry_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_bri_classification CHECK (
        classification IN (
            'MATCHED',
            'DEPOSIT_IN_TRANSIT',
            'OUTSTANDING_PAYMENT',
            'UNRECORDED_STATEMENT_CREDIT',
            'UNRECORDED_STATEMENT_DEBIT'
        )
    ),
    CONSTRAINT chk_bri_direction CHECK (direction IN ('CREDIT', 'DEBIT')),
    CONSTRAINT chk_bri_amounts CHECK (original_amount > 0 AND reconciled_amount > 0)
);

CREATE INDEX IF NOT EXISTS idx_bri_org_rec_class
    ON bank_reconciliation_item (organization_id, reconciliation_id, classification);
