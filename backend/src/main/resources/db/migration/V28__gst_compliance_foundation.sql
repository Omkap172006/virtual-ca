-- Stage 12B: GST Compliance Foundation, Structured Addresses, Provider Config & API Logging

-- 1. Structured address fields on organization (nullable, backwards-compatible)
ALTER TABLE organization
    ADD COLUMN IF NOT EXISTS address_line1 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS address_line2 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS city VARCHAR(100),
    ADD COLUMN IF NOT EXISTS pincode VARCHAR(6),
    ADD COLUMN IF NOT EXISTS state_code VARCHAR(2);

ALTER TABLE organization
    ADD CONSTRAINT chk_org_pincode CHECK (pincode IS NULL OR pincode ~ '^[1-9][0-9]{5}$'),
    ADD CONSTRAINT chk_org_state_code CHECK (state_code IS NULL OR state_code ~ '^[0-9]{2}$');

-- 2. Structured address fields on gst_settings (nullable, backwards-compatible)
ALTER TABLE gst_settings
    ADD COLUMN IF NOT EXISTS address_line1 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS address_line2 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS city VARCHAR(100),
    ADD COLUMN IF NOT EXISTS pincode VARCHAR(6);

ALTER TABLE gst_settings
    ADD CONSTRAINT chk_gst_settings_pincode CHECK (pincode IS NULL OR pincode ~ '^[1-9][0-9]{5}$');

-- 3. Structured address fields on customer (billing + shipping overrides)
ALTER TABLE customer
    ADD COLUMN IF NOT EXISTS address_line1 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS address_line2 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS city VARCHAR(100),
    ADD COLUMN IF NOT EXISTS pincode VARCHAR(6),
    ADD COLUMN IF NOT EXISTS state_code VARCHAR(2),
    ADD COLUMN IF NOT EXISTS shipping_address_line1 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS shipping_address_line2 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS shipping_city VARCHAR(100),
    ADD COLUMN IF NOT EXISTS shipping_pincode VARCHAR(6),
    ADD COLUMN IF NOT EXISTS shipping_state_code VARCHAR(2);

ALTER TABLE customer
    ADD CONSTRAINT chk_customer_pincode CHECK (pincode IS NULL OR pincode ~ '^[1-9][0-9]{5}$'),
    ADD CONSTRAINT chk_customer_state_code CHECK (state_code IS NULL OR state_code ~ '^[0-9]{2}$'),
    ADD CONSTRAINT chk_customer_ship_pincode CHECK (shipping_pincode IS NULL OR shipping_pincode ~ '^[1-9][0-9]{5}$'),
    ADD CONSTRAINT chk_customer_ship_state_code CHECK (shipping_state_code IS NULL OR shipping_state_code ~ '^[0-9]{2}$');

-- 4. Structured address fields on supplier
ALTER TABLE supplier
    ADD COLUMN IF NOT EXISTS address_line1 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS address_line2 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS city VARCHAR(100),
    ADD COLUMN IF NOT EXISTS pincode VARCHAR(6),
    ADD COLUMN IF NOT EXISTS state_code VARCHAR(2);

ALTER TABLE supplier
    ADD CONSTRAINT chk_supplier_pincode CHECK (pincode IS NULL OR pincode ~ '^[1-9][0-9]{5}$'),
    ADD CONSTRAINT chk_supplier_state_code CHECK (state_code IS NULL OR state_code ~ '^[0-9]{2}$');

-- 5. Dispatch-from and ship-to structured address overrides on gst_document
ALTER TABLE gst_document
    ADD COLUMN IF NOT EXISTS dispatch_from_address_line1 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS dispatch_from_address_line2 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS dispatch_from_city VARCHAR(100),
    ADD COLUMN IF NOT EXISTS dispatch_from_pincode VARCHAR(6),
    ADD COLUMN IF NOT EXISTS dispatch_from_state_code VARCHAR(2),
    ADD COLUMN IF NOT EXISTS ship_to_address_line1 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS ship_to_address_line2 VARCHAR(255),
    ADD COLUMN IF NOT EXISTS ship_to_city VARCHAR(100),
    ADD COLUMN IF NOT EXISTS ship_to_pincode VARCHAR(6),
    ADD COLUMN IF NOT EXISTS ship_to_state_code VARCHAR(2);

ALTER TABLE gst_document
    ADD CONSTRAINT chk_gst_doc_dispatch_pincode CHECK (dispatch_from_pincode IS NULL OR dispatch_from_pincode ~ '^[1-9][0-9]{5}$'),
    ADD CONSTRAINT chk_gst_doc_dispatch_state CHECK (dispatch_from_state_code IS NULL OR dispatch_from_state_code ~ '^[0-9]{2}$'),
    ADD CONSTRAINT chk_gst_doc_ship_pincode CHECK (ship_to_pincode IS NULL OR ship_to_pincode ~ '^[1-9][0-9]{5}$'),
    ADD CONSTRAINT chk_gst_doc_ship_state CHECK (ship_to_state_code IS NULL OR ship_to_state_code ~ '^[0-9]{2}$');

-- 6. Tenant-safe GST compliance provider configuration (supports multiple GSTINs per org)
CREATE TABLE gst_compliance_config (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    gstin VARCHAR(15) NOT NULL,
    environment VARCHAR(20) NOT NULL,
    provider_code VARCHAR(50) NOT NULL,
    client_id VARCHAR(255),
    client_secret_enc TEXT,
    api_username_enc TEXT,
    api_password_enc TEXT,
    einvoice_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    eway_bill_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_gst_comp_cfg_org_gstin_env UNIQUE (organization_id, gstin, environment),
    CONSTRAINT chk_gst_comp_cfg_env CHECK (environment IN ('MOCK', 'SANDBOX', 'PRODUCTION')),
    CONSTRAINT chk_gst_comp_cfg_gstin_len CHECK (char_length(gstin) = 15)
);

CREATE INDEX idx_gst_comp_cfg_org_active ON gst_compliance_config(organization_id, is_active);

-- 7. Tenant-safe GST compliance API audit/reliability log (secrets strictly redacted)
CREATE TABLE gst_compliance_api_log (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    gstin VARCHAR(15) NOT NULL,
    document_id UUID,
    provider_code VARCHAR(50) NOT NULL,
    environment VARCHAR(20) NOT NULL,
    operation_type VARCHAR(50) NOT NULL,
    outcome VARCHAR(20) NOT NULL,
    http_status INT,
    error_code VARCHAR(100),
    error_message VARCHAR(1000),
    redacted_request TEXT,
    redacted_response TEXT,
    attempted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actor_user_id UUID,
    actor_email VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_gst_comp_log_env CHECK (environment IN ('MOCK', 'SANDBOX', 'PRODUCTION')),
    CONSTRAINT chk_gst_comp_log_outcome CHECK (outcome IN ('SUCCESS', 'FAILURE', 'UNKNOWN')),
    CONSTRAINT fk_gst_comp_log_doc FOREIGN KEY (organization_id, document_id)
        REFERENCES gst_document(organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_gst_comp_log_org_attempted ON gst_compliance_api_log(organization_id, attempted_at DESC);
CREATE INDEX idx_gst_comp_log_org_doc ON gst_compliance_api_log(organization_id, document_id);
