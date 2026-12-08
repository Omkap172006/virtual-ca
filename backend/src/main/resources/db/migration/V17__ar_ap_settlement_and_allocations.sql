-- Stage 9A: AR/AP Settlement Foundation, Composite Tenant Keys, and Allocation Ledger

-- 1. Composite tenant-safe unique keys on existing AR/AP tables
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_gst_doc_org_id') THEN
        ALTER TABLE gst_document ADD CONSTRAINT uq_gst_doc_org_id UNIQUE (organization_id, id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_voucher_org_id') THEN
        ALTER TABLE accounting_voucher ADD CONSTRAINT uq_voucher_org_id UNIQUE (organization_id, id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_customer_org_id') THEN
        ALTER TABLE customer ADD CONSTRAINT uq_customer_org_id UNIQUE (organization_id, id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_supplier_org_id') THEN
        ALTER TABLE supplier ADD CONSTRAINT uq_supplier_org_id UNIQUE (organization_id, id);
    END IF;
END $$;

-- 2. Settlement summary fields on gst_document (for target invoices, bills, and debit notes)
ALTER TABLE gst_document
    ADD COLUMN IF NOT EXISTS paid_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    ADD COLUMN IF NOT EXISTS outstanding_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    ADD COLUMN IF NOT EXISTS settlement_status VARCHAR(20) NOT NULL DEFAULT 'UNPAID';

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_gst_doc_settlement_amounts') THEN
        ALTER TABLE gst_document ADD CONSTRAINT chk_gst_doc_settlement_amounts
            CHECK (paid_amount >= 0 AND outstanding_amount >= 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_gst_doc_settlement_status') THEN
        ALTER TABLE gst_document ADD CONSTRAINT chk_gst_doc_settlement_status
            CHECK (settlement_status IN ('UNPAID', 'PARTIAL', 'PAID'));
    END IF;
END $$;

-- 3. Safe historical backfill:
-- Only POSTED, non-reversal SALES_INVOICE, PURCHASE_BILL, SALES_DEBIT_NOTE, PURCHASE_DEBIT_NOTE.
-- Reverse-charge purchase documents post taxable_total to AP (matching GstDocumentService posting logic).
-- Credit notes, reversal documents, drafts, approved, cancelled, and reversed documents remain 0 / UNPAID.
UPDATE gst_document
SET paid_amount = 0.0000,
    outstanding_amount = CASE
        WHEN document_type IN ('PURCHASE_BILL', 'PURCHASE_DEBIT_NOTE') AND reverse_charge = TRUE
            THEN taxable_total
        ELSE grand_total
    END,
    settlement_status = 'UNPAID'
WHERE status = 'POSTED'
  AND reversal_of_document_id IS NULL
  AND document_type IN ('SALES_INVOICE', 'PURCHASE_BILL', 'SALES_DEBIT_NOTE', 'PURCHASE_DEBIT_NOTE');

-- 4. Voucher settlement summary (existing Receipts & Payments remain unallocated advances)
ALTER TABLE accounting_voucher
    ADD COLUMN IF NOT EXISTS allocated_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_voucher_allocated_amount') THEN
        ALTER TABLE accounting_voucher ADD CONSTRAINT chk_voucher_allocated_amount
            CHECK (allocated_amount >= 0);
    END IF;
END $$;

-- 5. Informational MSME metadata on supplier (no statutory tax disallowance calculations)
ALTER TABLE supplier
    ADD COLUMN IF NOT EXISTS is_msme BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS msme_udyam_number VARCHAR(30);

-- 6. Authoritative AR/AP Allocation Ledger
CREATE TABLE IF NOT EXISTS ar_ap_allocation (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    party_type VARCHAR(20) NOT NULL,
    customer_id UUID,
    supplier_id UUID,
    source_type VARCHAR(20) NOT NULL,
    source_voucher_id UUID,
    source_gst_document_id UUID,
    target_gst_document_id UUID NOT NULL,
    allocated_amount NUMERIC(19, 4) NOT NULL,
    allocation_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    reversal_reason VARCHAR(500),
    reversed_at TIMESTAMP WITH TIME ZONE,
    reversed_by UUID,
    created_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_alloc_party CHECK (
        (party_type = 'CUSTOMER' AND customer_id IS NOT NULL AND supplier_id IS NULL)
        OR
        (party_type = 'SUPPLIER' AND supplier_id IS NOT NULL AND customer_id IS NULL)
    ),
    CONSTRAINT chk_alloc_source CHECK (
        (source_type = 'VOUCHER' AND source_voucher_id IS NOT NULL AND source_gst_document_id IS NULL)
        OR
        (source_type = 'CREDIT_NOTE' AND source_gst_document_id IS NOT NULL AND source_voucher_id IS NULL)
    ),
    CONSTRAINT chk_alloc_amount_positive CHECK (allocated_amount > 0),
    CONSTRAINT chk_alloc_status CHECK (status IN ('ACTIVE', 'REVERSED')),
    CONSTRAINT fk_alloc_customer FOREIGN KEY (organization_id, customer_id)
        REFERENCES customer(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_alloc_supplier FOREIGN KEY (organization_id, supplier_id)
        REFERENCES supplier(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_alloc_source_voucher FOREIGN KEY (organization_id, source_voucher_id)
        REFERENCES accounting_voucher(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_alloc_source_gst_doc FOREIGN KEY (organization_id, source_gst_document_id)
        REFERENCES gst_document(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_alloc_target_gst_doc FOREIGN KEY (organization_id, target_gst_document_id)
        REFERENCES gst_document(organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_alloc_org_customer_status
    ON ar_ap_allocation(organization_id, party_type, customer_id, status);
CREATE INDEX IF NOT EXISTS idx_alloc_org_supplier_status
    ON ar_ap_allocation(organization_id, party_type, supplier_id, status);
CREATE INDEX IF NOT EXISTS idx_alloc_org_target_status
    ON ar_ap_allocation(organization_id, target_gst_document_id, status);
CREATE INDEX IF NOT EXISTS idx_alloc_org_source_voucher_status
    ON ar_ap_allocation(organization_id, source_voucher_id, status);
CREATE INDEX IF NOT EXISTS idx_alloc_org_source_doc_status
    ON ar_ap_allocation(organization_id, source_gst_document_id, status);
