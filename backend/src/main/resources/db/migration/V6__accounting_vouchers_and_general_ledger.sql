-- Stage 4 Phase C: Accounting Vouchers Multi-Line Structure and General Ledger Linkage

-- 1. Alter accounting_voucher table to support full lifecycle, financial year/period, and reversal links
ALTER TABLE accounting_voucher
    ADD COLUMN IF NOT EXISTS financial_year_id UUID REFERENCES financial_year(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS accounting_period_id UUID REFERENCES accounting_period(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS posting_date TIMESTAMP WITH TIME ZONE,
    ADD COLUMN IF NOT EXISTS posted_by_user_id UUID REFERENCES app_user(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS reversal_of_voucher_id UUID REFERENCES accounting_voucher(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS reversed_by_voucher_id UUID REFERENCES accounting_voucher(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS description TEXT;

CREATE INDEX IF NOT EXISTS idx_voucher_org_fy ON accounting_voucher(organization_id, financial_year_id);
CREATE INDEX IF NOT EXISTS idx_voucher_status ON accounting_voucher(organization_id, status);
CREATE INDEX IF NOT EXISTS idx_voucher_je ON accounting_voucher(journal_entry_id);

-- 2. Concurrency-safe atomic sequence table for voucher numbering per organization, type, and fiscal year
CREATE TABLE IF NOT EXISTS voucher_sequence (
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    voucher_type VARCHAR(50) NOT NULL,
    fiscal_year INT NOT NULL,
    last_sequence_number BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (organization_id, voucher_type, fiscal_year)
);

CREATE INDEX IF NOT EXISTS idx_voucher_sequence_org_type ON voucher_sequence(organization_id, voucher_type, fiscal_year);

-- 3. Voucher Lines table for multi-line double-entry voucher support
CREATE TABLE IF NOT EXISTS accounting_voucher_line (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    voucher_id UUID NOT NULL REFERENCES accounting_voucher(id) ON DELETE CASCADE,
    account_id UUID NOT NULL REFERENCES chart_of_accounts(id) ON DELETE RESTRICT,
    line_number INT NOT NULL,
    debit_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    credit_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    description VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_vl_amounts CHECK (debit_amount >= 0 AND credit_amount >= 0 AND (debit_amount > 0 OR credit_amount > 0))
);

CREATE INDEX IF NOT EXISTS idx_vl_voucher ON accounting_voucher_line(voucher_id);
CREATE INDEX IF NOT EXISTS idx_vl_account ON accounting_voucher_line(account_id);

-- 4. Copy existing narration to description if null
UPDATE accounting_voucher
SET description = narration
WHERE description IS NULL AND narration IS NOT NULL;

-- 5. Backfill voucher lines for any existing legacy vouchers that have primary and contra accounts
INSERT INTO accounting_voucher_line (id, voucher_id, account_id, line_number, debit_amount, credit_amount, description, created_at)
SELECT gen_random_uuid(), v.id, v.primary_account_id, 1, v.amount, 0.0000, v.narration, v.created_at
FROM accounting_voucher v
WHERE v.primary_account_id IS NOT NULL
  AND v.amount > 0
  AND NOT EXISTS (SELECT 1 FROM accounting_voucher_line vl WHERE vl.voucher_id = v.id);

INSERT INTO accounting_voucher_line (id, voucher_id, account_id, line_number, debit_amount, credit_amount, description, created_at)
SELECT gen_random_uuid(), v.id, v.contra_account_id, 2, 0.0000, v.amount, v.narration, v.created_at
FROM accounting_voucher v
WHERE v.contra_account_id IS NOT NULL
  AND v.amount > 0
  AND (SELECT count(*) FROM accounting_voucher_line vl WHERE vl.voucher_id = v.id) = 1;

