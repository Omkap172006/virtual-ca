-- Stage 7, Phase 3B: GST Return Periods, Return Submission Foundation, and ITC Management

ALTER TABLE gst_document_line
    ADD COLUMN supply_category VARCHAR(30) NOT NULL DEFAULT 'TAXABLE',
    ADD COLUMN itc_ineligible_reason VARCHAR(50);

ALTER TABLE gst_document_line
    ADD CONSTRAINT chk_gst_line_supply_category
        CHECK (supply_category IN ('TAXABLE', 'ZERO_RATED_EXPORT', 'ZERO_RATED_SEZ', 'NIL_RATED', 'EXEMPT', 'NON_GST'));

CREATE TABLE gst_return_period (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    financial_year_id UUID REFERENCES financial_year(id) ON DELETE SET NULL,
    period_code VARCHAR(20) NOT NULL,
    filing_frequency VARCHAR(20) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    due_date DATE,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    version BIGINT NOT NULL DEFAULT 0,
    created_by UUID,
    locked_by UUID,
    locked_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_gst_return_period_org_code UNIQUE (organization_id, period_code),
    CONSTRAINT chk_gst_rp_freq CHECK (filing_frequency IN ('MONTHLY', 'QUARTERLY')),
    CONSTRAINT chk_gst_rp_status CHECK (status IN ('OPEN', 'REVIEWED', 'FINALIZED', 'FILED')),
    CONSTRAINT chk_gst_rp_dates CHECK (end_date >= start_date)
);

CREATE INDEX idx_gst_rp_org_dates ON gst_return_period(organization_id, start_date, end_date);
CREATE INDEX idx_gst_rp_org_status ON gst_return_period(organization_id, status);

CREATE TABLE gst_return_submission (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    return_period_id UUID NOT NULL REFERENCES gst_return_period(id) ON DELETE CASCADE,
    return_type VARCHAR(20) NOT NULL,
    revision_number INT NOT NULL DEFAULT 1,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    payload_json JSONB,
    filing_reference VARCHAR(100),
    generated_by UUID,
    generated_at TIMESTAMP WITH TIME ZONE,
    finalized_by UUID,
    finalized_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_gst_return_sub_period_type_rev UNIQUE (organization_id, return_period_id, return_type, revision_number),
    CONSTRAINT chk_gst_sub_type CHECK (return_type IN ('GSTR1', 'GSTR3B')),
    CONSTRAINT chk_gst_sub_status CHECK (status IN ('DRAFT', 'FINALIZED', 'FILED', 'SUPERSEDED'))
);

CREATE INDEX idx_gst_sub_org_period ON gst_return_submission(organization_id, return_period_id, return_type);

CREATE TABLE gst_itc_entry (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    return_period_id UUID NOT NULL REFERENCES gst_return_period(id) ON DELETE CASCADE,
    source_document_id UUID NOT NULL REFERENCES gst_document(id) ON DELETE CASCADE,
    source_document_line_id UUID NOT NULL REFERENCES gst_document_line(id) ON DELETE CASCADE,
    entry_type VARCHAR(30) NOT NULL,
    accounting_itc_eligible BOOLEAN NOT NULL DEFAULT TRUE,
    statutory_status VARCHAR(30) NOT NULL DEFAULT 'PENDING_REVIEW',
    gstr2b_match_status VARCHAR(30) NOT NULL DEFAULT 'UNMATCHED',
    reverse_charge BOOLEAN NOT NULL DEFAULT FALSE,
    cgst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    sgst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    igst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    cess_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    reversed_cgst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    reversed_sgst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    reversed_igst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    reversed_cess_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    reclaimed_cgst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    reclaimed_sgst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    reclaimed_igst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    reclaimed_cess_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    ineligible_reason VARCHAR(50),
    notes TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_gst_itc_entry_org_doc_line UNIQUE (organization_id, source_document_id, source_document_line_id),
    CONSTRAINT chk_gst_itc_entry_type CHECK (entry_type IN ('ELIGIBLE_PURCHASE', 'RCM_ITC', 'PURCHASE_CREDIT_NOTE', 'REVERSAL_RULE_37', 'REVERSAL_RULE_42_43', 'REVERSAL_SEC_17_5', 'RECLAIM', 'MANUAL_ADJUSTMENT')),
    CONSTRAINT chk_gst_itc_stat_status CHECK (statutory_status IN ('PENDING_REVIEW', 'ELIGIBLE', 'INELIGIBLE', 'REVERSED', 'RECLAIMED')),
    CONSTRAINT chk_gst_itc_2b_status CHECK (gstr2b_match_status IN ('UNMATCHED', 'MATCHED', 'MISMATCH', 'MANUAL_OVERRIDE'))
);

CREATE INDEX idx_gst_itc_entry_org_period ON gst_itc_entry(organization_id, return_period_id);
CREATE INDEX idx_gst_itc_entry_org_doc ON gst_itc_entry(organization_id, source_document_id);

CREATE TABLE gst_itc_adjustment (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    return_period_id UUID NOT NULL REFERENCES gst_return_period(id) ON DELETE CASCADE,
    itc_entry_id UUID REFERENCES gst_itc_entry(id) ON DELETE SET NULL,
    source_document_id UUID REFERENCES gst_document(id) ON DELETE SET NULL,
    source_document_line_id UUID REFERENCES gst_document_line(id) ON DELETE SET NULL,
    entry_type VARCHAR(30) NOT NULL,
    cgst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    sgst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    igst_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    cess_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    gstr2b_match_status VARCHAR(30),
    reason VARCHAR(255) NOT NULL,
    notes TEXT,
    created_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_gst_itc_adj_type CHECK (entry_type IN ('ELIGIBLE_PURCHASE', 'RCM_ITC', 'PURCHASE_CREDIT_NOTE', 'REVERSAL_RULE_37', 'REVERSAL_RULE_42_43', 'REVERSAL_SEC_17_5', 'RECLAIM', 'MANUAL_ADJUSTMENT')),
    CONSTRAINT chk_gst_itc_adj_2b CHECK (gstr2b_match_status IS NULL OR gstr2b_match_status IN ('UNMATCHED', 'MATCHED', 'MISMATCH', 'MANUAL_OVERRIDE'))
);

CREATE INDEX idx_gst_itc_adj_org_period ON gst_itc_adjustment(organization_id, return_period_id, created_at DESC);
CREATE INDEX idx_gst_itc_adj_entry ON gst_itc_adjustment(itc_entry_id);
