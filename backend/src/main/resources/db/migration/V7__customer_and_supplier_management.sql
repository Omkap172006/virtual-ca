-- Stage 4 Phase E: Customer & Supplier Management, Enhanced Party Linkage, and Dashboard Indexes

-- 1. Enhance Customer table
ALTER TABLE customer
    ADD COLUMN IF NOT EXISTS customer_code VARCHAR(50),
    ADD COLUMN IF NOT EXISTS contact_person VARCHAR(255),
    ADD COLUMN IF NOT EXISTS billing_address TEXT,
    ADD COLUMN IF NOT EXISTS shipping_address TEXT,
    ADD COLUMN IF NOT EXISTS country VARCHAR(100) DEFAULT 'India',
    ADD COLUMN IF NOT EXISTS state VARCHAR(100),
    ADD COLUMN IF NOT EXISTS gstin VARCHAR(50),
    ADD COLUMN IF NOT EXISTS pan VARCHAR(50),
    ADD COLUMN IF NOT EXISTS currency VARCHAR(10) DEFAULT 'INR',
    ADD COLUMN IF NOT EXISTS credit_limit NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    ADD COLUMN IF NOT EXISTS payment_terms VARCHAR(100);

-- Backfill billing_address and gstin from legacy address and tax_id
UPDATE customer SET billing_address = address WHERE billing_address IS NULL AND address IS NOT NULL;
UPDATE customer SET gstin = tax_id WHERE gstin IS NULL AND tax_id IS NOT NULL;

-- Backfill customer_code for existing customers
WITH numbered_cust AS (
    SELECT id, 'CUST-' || LPAD(CAST(ROW_NUMBER() OVER (PARTITION BY organization_id ORDER BY created_at, id) AS VARCHAR), 4, '0') as gen_code
    FROM customer
    WHERE customer_code IS NULL
)
UPDATE customer c
SET customer_code = nc.gen_code
FROM numbered_cust nc
WHERE c.id = nc.id;

-- Ensure default customer_code for any remaining
UPDATE customer
SET customer_code = 'CUST-' || SUBSTRING(REPLACE(CAST(id AS VARCHAR), '-', ''), 1, 6)
WHERE customer_code IS NULL;

ALTER TABLE customer ALTER COLUMN customer_code SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uq_customer_org_code'
    ) THEN
        ALTER TABLE customer ADD CONSTRAINT uq_customer_org_code UNIQUE (organization_id, customer_code);
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_customer_org_code ON customer(organization_id, customer_code);
CREATE INDEX IF NOT EXISTS idx_customer_org_active ON customer(organization_id, is_active);
CREATE INDEX IF NOT EXISTS idx_customer_receivable ON customer(receivable_account_id);

-- 2. Enhance Supplier table
ALTER TABLE supplier
    ADD COLUMN IF NOT EXISTS supplier_code VARCHAR(50),
    ADD COLUMN IF NOT EXISTS contact_person VARCHAR(255),
    ADD COLUMN IF NOT EXISTS country VARCHAR(100) DEFAULT 'India',
    ADD COLUMN IF NOT EXISTS state VARCHAR(100),
    ADD COLUMN IF NOT EXISTS gstin VARCHAR(50),
    ADD COLUMN IF NOT EXISTS pan VARCHAR(50),
    ADD COLUMN IF NOT EXISTS currency VARCHAR(10) DEFAULT 'INR',
    ADD COLUMN IF NOT EXISTS payment_terms VARCHAR(100);

-- Backfill gstin from legacy tax_id
UPDATE supplier SET gstin = tax_id WHERE gstin IS NULL AND tax_id IS NOT NULL;

-- Backfill supplier_code for existing suppliers
WITH numbered_supp AS (
    SELECT id, 'SUPP-' || LPAD(CAST(ROW_NUMBER() OVER (PARTITION BY organization_id ORDER BY created_at, id) AS VARCHAR), 4, '0') as gen_code
    FROM supplier
    WHERE supplier_code IS NULL
)
UPDATE supplier s
SET supplier_code = ns.gen_code
FROM numbered_supp ns
WHERE s.id = ns.id;

UPDATE supplier
SET supplier_code = 'SUPP-' || SUBSTRING(REPLACE(CAST(id AS VARCHAR), '-', ''), 1, 6)
WHERE supplier_code IS NULL;

ALTER TABLE supplier ALTER COLUMN supplier_code SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uq_supplier_org_code'
    ) THEN
        ALTER TABLE supplier ADD CONSTRAINT uq_supplier_org_code UNIQUE (organization_id, supplier_code);
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_supplier_org_code ON supplier(organization_id, supplier_code);
CREATE INDEX IF NOT EXISTS idx_supplier_org_active ON supplier(organization_id, is_active);
CREATE INDEX IF NOT EXISTS idx_supplier_payable ON supplier(payable_account_id);

-- 3. Link customer and supplier to vouchers
ALTER TABLE accounting_voucher
    ADD COLUMN IF NOT EXISTS customer_id UUID REFERENCES customer(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS supplier_id UUID REFERENCES supplier(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_voucher_org_customer ON accounting_voucher(organization_id, customer_id);
CREATE INDEX IF NOT EXISTS idx_voucher_org_supplier ON accounting_voucher(organization_id, supplier_id);

