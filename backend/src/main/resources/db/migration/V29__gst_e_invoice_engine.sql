-- Stage 12C: GST E-Invoice Engine Schema (IRN lifecycle, immutable attempt history, tenant-safe FKs)

ALTER TABLE gst_compliance_config
    ADD CONSTRAINT uq_gst_comp_cfg_org_id UNIQUE (organization_id, id);

CREATE TABLE gst_e_invoice (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    compliance_config_id UUID NOT NULL,
    document_id UUID NOT NULL,
    document_type VARCHAR(30) NOT NULL,
    document_number VARCHAR(50) NOT NULL,
    document_date DATE NOT NULL,
    seller_gstin VARCHAR(15) NOT NULL,
    buyer_gstin VARCHAR(15),
    provider_code VARCHAR(50) NOT NULL,
    environment VARCHAR(20) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'NOT_GENERATED',
    irn VARCHAR(100),
    ack_no VARCHAR(60),
    ack_date TIMESTAMP WITH TIME ZONE,
    signed_invoice TEXT,
    signed_qr_code TEXT,
    last_idempotency_key VARCHAR(120),
    attempt_count INT NOT NULL DEFAULT 0,
    last_error_code VARCHAR(100),
    last_error_message VARCHAR(1000),
    cancel_reason_code VARCHAR(20),
    cancel_remark VARCHAR(255),
    cancelled_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_gst_einv_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_gst_einv_org_doc UNIQUE (organization_id, document_id),
    CONSTRAINT fk_einv_doc FOREIGN KEY (organization_id, document_id)
        REFERENCES gst_document(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_einv_cfg FOREIGN KEY (organization_id, compliance_config_id)
        REFERENCES gst_compliance_config(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_gst_einv_env CHECK (environment IN ('MOCK', 'SANDBOX', 'PRODUCTION')),
    CONSTRAINT chk_gst_einv_status CHECK (status IN (
        'NOT_GENERATED', 'PENDING', 'GENERATED', 'FAILED', 'UNKNOWN', 'CANCEL_PENDING', 'CANCELLED'
    ))
);

CREATE UNIQUE INDEX uq_gst_einv_org_active_irn ON gst_e_invoice(organization_id, irn) WHERE irn IS NOT NULL;
CREATE INDEX idx_gst_einv_org_status ON gst_e_invoice(organization_id, status);

CREATE TABLE gst_e_invoice_attempt (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    e_invoice_id UUID NOT NULL,
    document_id UUID NOT NULL,
    operation_type VARCHAR(30) NOT NULL,
    idempotency_key VARCHAR(120),
    provider_code VARCHAR(50) NOT NULL,
    environment VARCHAR(20) NOT NULL,
    outcome VARCHAR(20) NOT NULL,
    simulated BOOLEAN NOT NULL DEFAULT TRUE,
    http_status INT,
    irn VARCHAR(100),
    ack_no VARCHAR(60),
    ack_date TIMESTAMP WITH TIME ZONE,
    error_code VARCHAR(100),
    error_message VARCHAR(1000),
    redacted_request TEXT,
    redacted_response TEXT,
    actor_user_id UUID,
    actor_email VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_einv_att_einv FOREIGN KEY (organization_id, e_invoice_id)
        REFERENCES gst_e_invoice(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_einv_att_doc FOREIGN KEY (organization_id, document_id)
        REFERENCES gst_document(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_gst_einv_att_op CHECK (operation_type IN ('GENERATE_IRN', 'GET_IRN', 'CANCEL_IRN')),
    CONSTRAINT chk_gst_einv_att_env CHECK (environment IN ('MOCK', 'SANDBOX', 'PRODUCTION')),
    CONSTRAINT chk_gst_einv_att_outcome CHECK (outcome IN ('PENDING', 'SUCCESS', 'FAILURE', 'UNKNOWN'))
);

CREATE UNIQUE INDEX uq_gst_einv_att_idem
    ON gst_e_invoice_attempt(organization_id, document_id, operation_type, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE INDEX idx_gst_einv_att_org_doc ON gst_e_invoice_attempt(organization_id, document_id, created_at DESC);
