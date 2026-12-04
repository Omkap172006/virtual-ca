-- Stage 7, Phase 1: GST Foundation (Settings, Tax Rates, HSN/SAC Master)

CREATE TABLE gst_settings (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL UNIQUE REFERENCES organizations(id),
    gstin VARCHAR(15) NOT NULL,
    legal_name VARCHAR(255) NOT NULL,
    trade_name VARCHAR(255),
    state_code VARCHAR(2) NOT NULL,
    registration_type VARCHAR(30) NOT NULL,
    effective_from DATE NOT NULL,
    filing_frequency VARCHAR(20) NOT NULL DEFAULT 'MONTHLY',
    output_cgst_account_id UUID REFERENCES chart_of_accounts(id),
    output_sgst_account_id UUID REFERENCES chart_of_accounts(id),
    output_igst_account_id UUID REFERENCES chart_of_accounts(id),
    output_cess_account_id UUID REFERENCES chart_of_accounts(id),
    input_cgst_account_id UUID REFERENCES chart_of_accounts(id),
    input_sgst_account_id UUID REFERENCES chart_of_accounts(id),
    input_igst_account_id UUID REFERENCES chart_of_accounts(id),
    input_cess_account_id UUID REFERENCES chart_of_accounts(id),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_gst_settings_org_gstin ON gst_settings(organization_id, gstin);

CREATE TABLE gst_tax_rates (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    rate_percent NUMERIC(7, 4) NOT NULL,
    cess_percent NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    effective_from DATE NOT NULL,
    effective_to DATE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_gst_tax_rate_percent CHECK (rate_percent >= 0 AND rate_percent <= 100),
    CONSTRAINT chk_gst_cess_percent CHECK (cess_percent >= 0 AND cess_percent <= 100),
    CONSTRAINT chk_gst_tax_rate_dates CHECK (effective_to IS NULL OR effective_to >= effective_from)
);

CREATE INDEX idx_gst_tax_rates_org_active ON gst_tax_rates(organization_id, is_active);
CREATE INDEX idx_gst_tax_rates_org_name_dates ON gst_tax_rates(organization_id, name, effective_from, effective_to);

CREATE TABLE gst_hsn_sac_codes (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    code VARCHAR(16) NOT NULL,
    code_type VARCHAR(10) NOT NULL,
    description VARCHAR(500) NOT NULL,
    default_tax_rate_id UUID REFERENCES gst_tax_rates(id),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_gst_hsn_sac_org_code UNIQUE (organization_id, code),
    CONSTRAINT chk_gst_code_type CHECK (code_type IN ('HSN', 'SAC'))
);

CREATE INDEX idx_gst_hsn_sac_org_active ON gst_hsn_sac_codes(organization_id, is_active);
CREATE INDEX idx_gst_hsn_sac_org_type ON gst_hsn_sac_codes(organization_id, code_type);
