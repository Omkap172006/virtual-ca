-- Stage 4: Professional Accounting Engine Schema Migration

-- 1. Financial Year
CREATE TABLE IF NOT EXISTS financial_year (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    is_closed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_fy_org_name UNIQUE (organization_id, name)
);

CREATE INDEX IF NOT EXISTS idx_fy_org ON financial_year(organization_id);

-- 2. Accounting Periods
CREATE TABLE IF NOT EXISTS accounting_period (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    financial_year_id UUID NOT NULL REFERENCES financial_year(id) ON DELETE CASCADE,
    period_number INT NOT NULL,
    period_name VARCHAR(50) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    is_closed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_period_org_num UNIQUE (organization_id, financial_year_id, period_number)
);

CREATE INDEX IF NOT EXISTS idx_period_org_fy ON accounting_period(organization_id, financial_year_id);

-- 3. Chart of Accounts
CREATE TABLE IF NOT EXISTS chart_of_accounts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    account_code VARCHAR(50) NOT NULL,
    account_name VARCHAR(255) NOT NULL,
    account_type VARCHAR(50) NOT NULL,
    account_subtype VARCHAR(100),
    parent_account_id UUID REFERENCES chart_of_accounts(id) ON DELETE SET NULL,
    description VARCHAR(500),
    normal_balance VARCHAR(10) NOT NULL,
    opening_balance NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    current_balance NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_system_account BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_coa_org_code UNIQUE (organization_id, account_code)
);

CREATE INDEX IF NOT EXISTS idx_coa_org ON chart_of_accounts(organization_id);
CREATE INDEX IF NOT EXISTS idx_coa_type ON chart_of_accounts(organization_id, account_type);
CREATE INDEX IF NOT EXISTS idx_coa_code ON chart_of_accounts(organization_id, account_code);

-- 4. Journal Entries
CREATE TABLE IF NOT EXISTS journal_entry (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    entry_number VARCHAR(100) NOT NULL,
    entry_date DATE NOT NULL,
    posting_date TIMESTAMP WITH TIME ZONE,
    financial_period_id UUID REFERENCES accounting_period(id) ON DELETE SET NULL,
    reference_number VARCHAR(100),
    description TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    total_debit NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    total_credit NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    source_voucher_id UUID,
    reversal_of_entry_id UUID REFERENCES journal_entry(id) ON DELETE SET NULL,
    reversed_by_entry_id UUID REFERENCES journal_entry(id) ON DELETE SET NULL,
    created_by_user_id UUID REFERENCES app_user(id) ON DELETE SET NULL,
    posted_by_user_id UUID REFERENCES app_user(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_je_org_number UNIQUE (organization_id, entry_number)
);

CREATE INDEX IF NOT EXISTS idx_je_org_date ON journal_entry(organization_id, entry_date DESC);
CREATE INDEX IF NOT EXISTS idx_je_status ON journal_entry(organization_id, status);

-- 5. Journal Entry Lines
CREATE TABLE IF NOT EXISTS journal_entry_line (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    journal_entry_id UUID NOT NULL REFERENCES journal_entry(id) ON DELETE CASCADE,
    account_id UUID NOT NULL REFERENCES chart_of_accounts(id) ON DELETE RESTRICT,
    line_number INT NOT NULL,
    debit_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    credit_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    description VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_line_amounts CHECK (debit_amount >= 0 AND credit_amount >= 0 AND (debit_amount > 0 OR credit_amount > 0))
);

CREATE INDEX IF NOT EXISTS idx_jel_entry ON journal_entry_line(journal_entry_id);
CREATE INDEX IF NOT EXISTS idx_jel_account ON journal_entry_line(account_id);

-- 6. Accounting Vouchers
CREATE TABLE IF NOT EXISTS accounting_voucher (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    voucher_number VARCHAR(100) NOT NULL,
    voucher_type VARCHAR(50) NOT NULL,
    voucher_date DATE NOT NULL,
    amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    primary_account_id UUID REFERENCES chart_of_accounts(id) ON DELETE RESTRICT,
    contra_account_id UUID REFERENCES chart_of_accounts(id) ON DELETE RESTRICT,
    reference_number VARCHAR(100),
    narration TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'POSTED',
    journal_entry_id UUID REFERENCES journal_entry(id) ON DELETE SET NULL,
    created_by_user_id UUID REFERENCES app_user(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_voucher_org_num UNIQUE (organization_id, voucher_number)
);

CREATE INDEX IF NOT EXISTS idx_voucher_org_date ON accounting_voucher(organization_id, voucher_date DESC);
CREATE INDEX IF NOT EXISTS idx_voucher_type ON accounting_voucher(organization_id, voucher_type);

-- 7. Customers
CREATE TABLE IF NOT EXISTS customer (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255),
    phone VARCHAR(50),
    address VARCHAR(500),
    tax_id VARCHAR(100),
    receivable_account_id UUID REFERENCES chart_of_accounts(id) ON DELETE SET NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_customer_org ON customer(organization_id);

-- 8. Suppliers
CREATE TABLE IF NOT EXISTS supplier (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255),
    phone VARCHAR(50),
    address VARCHAR(500),
    tax_id VARCHAR(100),
    payable_account_id UUID REFERENCES chart_of_accounts(id) ON DELETE SET NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_supplier_org ON supplier(organization_id);

