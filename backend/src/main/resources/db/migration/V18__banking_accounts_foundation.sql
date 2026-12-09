-- Stage 10A: Bank Account Foundation & Chart of Accounts Ledger Integration

-- 1. Schema-safe composite unique key on chart_of_accounts(organization_id, id)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'uq_coa_org_id'
          AND conrelid = 'chart_of_accounts'::regclass
    ) THEN
        ALTER TABLE chart_of_accounts ADD CONSTRAINT uq_coa_org_id UNIQUE (organization_id, id);
    END IF;
END $$;

-- 2. Bank Account Master table (never stores internet banking credentials, PINs, or OTPs)
CREATE TABLE IF NOT EXISTS bank_account (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    ledger_account_id UUID NOT NULL,
    account_holder_name VARCHAR(255) NOT NULL,
    bank_name VARCHAR(255) NOT NULL,
    branch_name VARCHAR(255),
    account_number_last4 VARCHAR(4) NOT NULL,
    account_number_masked VARCHAR(32) NOT NULL,
    ifsc_code VARCHAR(11),
    account_type VARCHAR(20) NOT NULL DEFAULT 'CURRENT',
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    opening_balance NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    opening_balance_date DATE,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_bank_account_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_bank_account_org_ledger UNIQUE (organization_id, ledger_account_id),
    CONSTRAINT fk_bank_account_coa_org FOREIGN KEY (organization_id, ledger_account_id)
        REFERENCES chart_of_accounts(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_bank_account_type CHECK (account_type IN ('SAVINGS', 'CURRENT', 'OVERDRAFT', 'CC')),
    CONSTRAINT chk_bank_account_last4 CHECK (char_length(account_number_last4) = 4),
    CONSTRAINT chk_bank_account_ifsc CHECK (ifsc_code IS NULL OR char_length(ifsc_code) = 11)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_bank_account_org_default
    ON bank_account (organization_id)
    WHERE is_default = TRUE;

CREATE INDEX IF NOT EXISTS idx_bank_account_org_active
    ON bank_account (organization_id, is_active);
