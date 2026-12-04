-- Stage 4 Phase E: Add company_name and opening_balance to customer and supplier, plus lookup indexes

ALTER TABLE customer
    ADD COLUMN IF NOT EXISTS company_name VARCHAR(255),
    ADD COLUMN IF NOT EXISTS opening_balance NUMERIC(19, 4) NOT NULL DEFAULT 0.0000;

ALTER TABLE supplier
    ADD COLUMN IF NOT EXISTS company_name VARCHAR(255),
    ADD COLUMN IF NOT EXISTS opening_balance NUMERIC(19, 4) NOT NULL DEFAULT 0.0000;

CREATE INDEX IF NOT EXISTS idx_customer_org_email ON customer(organization_id, LOWER(email)) WHERE email IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_customer_org_gstin ON customer(organization_id, UPPER(gstin)) WHERE gstin IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_supplier_org_email ON supplier(organization_id, LOWER(email)) WHERE email IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_supplier_org_gstin ON supplier(organization_id, UPPER(gstin)) WHERE gstin IS NOT NULL;
