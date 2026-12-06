-- Stage 7, Phase 2B: GST Transactions (Invoices, Purchase Bills, Credit/Debit Notes & Atomic Numbering)

CREATE TABLE gst_document (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    document_type VARCHAR(30) NOT NULL,
    document_number VARCHAR(50) NOT NULL,
    document_date DATE NOT NULL,
    due_date DATE,
    party_type VARCHAR(20) NOT NULL,
    party_id UUID NOT NULL,
    party_name VARCHAR(255) NOT NULL,
    party_gstin VARCHAR(15),
    supplier_state_code VARCHAR(2) NOT NULL,
    place_of_supply_state_code VARCHAR(2) NOT NULL,
    supply_type VARCHAR(20) NOT NULL,
    reverse_charge BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    original_document_id UUID REFERENCES gst_document(id) ON DELETE SET NULL,
    reversal_of_document_id UUID REFERENCES gst_document(id) ON DELETE SET NULL,
    reversed_by_document_id UUID REFERENCES gst_document(id) ON DELETE SET NULL,
    financial_year_id UUID REFERENCES financial_year(id) ON DELETE SET NULL,
    accounting_period_id UUID REFERENCES accounting_period(id) ON DELETE SET NULL,
    journal_entry_id UUID REFERENCES journal_entry(id) ON DELETE SET NULL,
    subtotal_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    discount_total NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    taxable_total NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    cgst_total NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    sgst_total NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    igst_total NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    cess_total NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    round_off_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    grand_total NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    notes TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    created_by UUID,
    posted_by UUID,
    posted_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_gst_doc_org_type_num UNIQUE (organization_id, document_type, document_number),
    CONSTRAINT chk_gst_doc_type CHECK (document_type IN ('SALES_INVOICE', 'PURCHASE_BILL', 'SALES_CREDIT_NOTE', 'PURCHASE_CREDIT_NOTE', 'SALES_DEBIT_NOTE', 'PURCHASE_DEBIT_NOTE')),
    CONSTRAINT chk_gst_doc_party_type CHECK (party_type IN ('CUSTOMER', 'SUPPLIER')),
    CONSTRAINT chk_gst_doc_supply_type CHECK (supply_type IN ('INTRA_STATE', 'INTER_STATE')),
    CONSTRAINT chk_gst_doc_status CHECK (status IN ('DRAFT', 'APPROVED', 'POSTED', 'CANCELLED', 'REVERSED'))
);

CREATE INDEX idx_gst_doc_org_type_date ON gst_document(organization_id, document_type, document_date);
CREATE INDEX idx_gst_doc_org_status ON gst_document(organization_id, status);
CREATE INDEX idx_gst_doc_org_party ON gst_document(organization_id, party_id);
CREATE INDEX idx_gst_doc_je ON gst_document(journal_entry_id);

CREATE TABLE gst_document_line (
    id UUID PRIMARY KEY,
    document_id UUID NOT NULL REFERENCES gst_document(id) ON DELETE CASCADE,
    line_number INT NOT NULL,
    description VARCHAR(500) NOT NULL,
    hsn_sac_code VARCHAR(16),
    quantity NUMERIC(19, 4) NOT NULL,
    unit_price NUMERIC(19, 4) NOT NULL,
    discount_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    tax_rate_id UUID REFERENCES gst_tax_rates(id) ON DELETE SET NULL,
    tax_rate_name VARCHAR(100),
    tax_rate_percent NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    cess_percent NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    taxable_value NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    cgst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    sgst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    igst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    cess_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    line_total NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    account_id UUID NOT NULL REFERENCES chart_of_accounts(id) ON DELETE RESTRICT,
    itc_eligible BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_gst_line_qty CHECK (quantity > 0),
    CONSTRAINT chk_gst_line_price CHECK (unit_price >= 0),
    CONSTRAINT chk_gst_line_discount CHECK (discount_amount >= 0)
);

CREATE INDEX idx_gst_doc_line_doc ON gst_document_line(document_id);
CREATE INDEX idx_gst_doc_line_account ON gst_document_line(account_id);

CREATE TABLE gst_document_sequence (
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    document_type VARCHAR(30) NOT NULL,
    fiscal_year INT NOT NULL,
    last_sequence_number BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (organization_id, document_type, fiscal_year)
);
