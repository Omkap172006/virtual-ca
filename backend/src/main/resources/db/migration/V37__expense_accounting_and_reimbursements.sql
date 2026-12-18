-- Stage 14C: Expense Approval, GL Accrual & Payment Voucher Reimbursement

DO $$
DECLARE
    con_name TEXT;
BEGIN
    SELECT c.conname INTO con_name
    FROM pg_constraint c
    JOIN pg_class t ON t.oid = c.conrelid
    WHERE t.relname = 'expense_claim'
      AND c.contype = 'c'
      AND pg_get_constraintdef(c.oid) LIKE '%status%';
    IF con_name IS NOT NULL THEN
        EXECUTE format('ALTER TABLE expense_claim DROP CONSTRAINT %I', con_name);
    END IF;
END $$;

ALTER TABLE expense_claim
    ADD COLUMN IF NOT EXISTS approved_by UUID,
    ADD COLUMN IF NOT EXISTS approved_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS rejected_by UUID,
    ADD COLUMN IF NOT EXISTS rejected_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS rejection_reason VARCHAR(500),
    ADD COLUMN IF NOT EXISTS cancelled_by UUID,
    ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(500),
    ADD COLUMN IF NOT EXISTS accrued_at TIMESTAMPTZ;

ALTER TABLE expense_claim
    ADD CONSTRAINT chk_exp_claim_status CHECK (
        status IN (
            'DRAFT',
            'SUBMITTED',
            'APPROVED',
            'REJECTED',
            'CANCELLED',
            'ACCRUED',
            'PARTIALLY_PAID',
            'PAID'
        )
    );

CREATE TABLE expense_accounting_record (
    id                        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id           UUID NOT NULL REFERENCES organization(id),
    expense_claim_id          UUID NOT NULL,
    journal_entry_id          UUID NOT NULL,
    accounting_period_id      UUID,
    posting_date              DATE NOT NULL,
    payable_account_id        UUID NOT NULL,
    accrued_amount            NUMERIC(19, 4) NOT NULL CHECK (accrued_amount > 0),
    accounting_status         VARCHAR(20) NOT NULL DEFAULT 'POSTED' CHECK (accounting_status IN ('POSTED', 'REVERSED')),
    posted_by                 UUID,
    posted_at                 TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    reversal_journal_entry_id UUID,
    reversed_by               UUID,
    reversed_at               TIMESTAMPTZ,
    reversal_reason           VARCHAR(500),
    version                   BIGINT NOT NULL DEFAULT 0,
    created_at                TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at                TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_exp_acc_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_exp_acc_claim UNIQUE (organization_id, expense_claim_id),
    CONSTRAINT uq_exp_acc_je UNIQUE (organization_id, journal_entry_id),
    CONSTRAINT fk_exp_acc_claim FOREIGN KEY (organization_id, expense_claim_id)
        REFERENCES expense_claim (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_exp_acc_je FOREIGN KEY (organization_id, journal_entry_id)
        REFERENCES journal_entry (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_exp_acc_rev_je FOREIGN KEY (organization_id, reversal_journal_entry_id)
        REFERENCES journal_entry (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_exp_acc_payable_acct FOREIGN KEY (organization_id, payable_account_id)
        REFERENCES chart_of_accounts (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_exp_acc_org_status ON expense_accounting_record (organization_id, accounting_status);
CREATE INDEX idx_exp_acc_je ON expense_accounting_record (organization_id, journal_entry_id);

CREATE TABLE expense_reimbursement_allocation (
    id                           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id              UUID NOT NULL REFERENCES organization(id),
    expense_claim_id             UUID NOT NULL,
    expense_accounting_record_id UUID NOT NULL,
    payment_voucher_id           UUID NOT NULL,
    payment_account_id           UUID NOT NULL,
    payment_amount               NUMERIC(19, 4) NOT NULL CHECK (payment_amount > 0),
    payment_date                 DATE NOT NULL,
    payment_reference            VARCHAR(120),
    status                       VARCHAR(20) NOT NULL DEFAULT 'POSTED' CHECK (status IN ('POSTED', 'REVERSED')),
    reversal_voucher_id          UUID,
    reversal_journal_entry_id    UUID,
    reversed_by                  UUID,
    reversed_at                  TIMESTAMPTZ,
    reversal_reason              VARCHAR(500),
    created_by                   UUID,
    version                      BIGINT NOT NULL DEFAULT 0,
    created_at                   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at                   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_exp_reimb_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_exp_reimb_voucher UNIQUE (organization_id, payment_voucher_id),
    CONSTRAINT fk_exp_reimb_claim FOREIGN KEY (organization_id, expense_claim_id)
        REFERENCES expense_claim (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_exp_reimb_acc FOREIGN KEY (organization_id, expense_accounting_record_id)
        REFERENCES expense_accounting_record (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_exp_reimb_voucher FOREIGN KEY (organization_id, payment_voucher_id)
        REFERENCES accounting_voucher (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_exp_reimb_pay_acct FOREIGN KEY (organization_id, payment_account_id)
        REFERENCES chart_of_accounts (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_exp_reimb_rev_voucher FOREIGN KEY (organization_id, reversal_voucher_id)
        REFERENCES accounting_voucher (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_exp_reimb_rev_je FOREIGN KEY (organization_id, reversal_journal_entry_id)
        REFERENCES journal_entry (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_exp_reimb_claim ON expense_reimbursement_allocation (organization_id, expense_claim_id, status);
CREATE INDEX idx_exp_reimb_acc ON expense_reimbursement_allocation (organization_id, expense_accounting_record_id, status);
CREATE INDEX idx_exp_reimb_voucher ON expense_reimbursement_allocation (organization_id, payment_voucher_id);
