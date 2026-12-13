-- Stage 12D: GST E-Way Bill Engine Schema (Part A/B, lifecycle, validity, immutable attempt history)

CREATE TABLE gst_e_way_bill (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    compliance_config_id UUID NOT NULL,
    document_id UUID NOT NULL,
    e_invoice_id UUID,
    ewb_no VARCHAR(50),
    document_number VARCHAR(50) NOT NULL,
    document_type VARCHAR(30) NOT NULL,
    document_date DATE NOT NULL,
    supply_type VARCHAR(20) NOT NULL,
    transaction_type VARCHAR(30) NOT NULL DEFAULT 'REGULAR',
    from_gstin VARCHAR(15),
    to_gstin VARCHAR(15),
    dispatch_from_address VARCHAR(500),
    dispatch_from_city VARCHAR(100),
    from_pincode VARCHAR(6) NOT NULL,
    dispatch_from_state_code VARCHAR(2) NOT NULL,
    ship_to_address VARCHAR(500),
    ship_to_city VARCHAR(100),
    to_pincode VARCHAR(6) NOT NULL,
    ship_to_state_code VARCHAR(2) NOT NULL,
    distance_km INT NOT NULL,
    trans_mode VARCHAR(20),
    transporter_id VARCHAR(15),
    transporter_name VARCHAR(255),
    trans_doc_no VARCHAR(50),
    trans_doc_date DATE,
    vehicle_no VARCHAR(20),
    vehicle_type VARCHAR(20),
    generated_at TIMESTAMP WITH TIME ZONE,
    valid_from TIMESTAMP WITH TIME ZONE,
    valid_until TIMESTAMP WITH TIME ZONE,
    estimated_valid_until TIMESTAMP WITH TIME ZONE,
    status VARCHAR(30) NOT NULL DEFAULT 'NOT_GENERATED',
    cancel_reason_code VARCHAR(20),
    cancel_remark VARCHAR(255),
    cancelled_at TIMESTAMP WITH TIME ZONE,
    extension_count INT NOT NULL DEFAULT 0,
    last_extension_reason_code VARCHAR(20),
    last_extension_remark VARCHAR(255),
    last_extended_at TIMESTAMP WITH TIME ZONE,
    provider_code VARCHAR(50) NOT NULL,
    environment VARCHAR(20) NOT NULL,
    last_idempotency_key VARCHAR(120),
    attempt_count INT NOT NULL DEFAULT 0,
    last_error_code VARCHAR(100),
    last_error_message VARCHAR(1000),
    version BIGINT NOT NULL DEFAULT 0,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_gst_ewb_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_gst_ewb_org_doc UNIQUE (organization_id, document_id),
    CONSTRAINT fk_ewb_doc FOREIGN KEY (organization_id, document_id)
        REFERENCES gst_document(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_ewb_cfg FOREIGN KEY (organization_id, compliance_config_id)
        REFERENCES gst_compliance_config(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_ewb_einv FOREIGN KEY (organization_id, e_invoice_id)
        REFERENCES gst_e_invoice(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_gst_ewb_env CHECK (environment IN ('MOCK', 'SANDBOX', 'PRODUCTION')),
    CONSTRAINT chk_gst_ewb_status CHECK (status IN (
        'NOT_GENERATED', 'PENDING', 'GENERATED', 'ACTIVE', 'EXPIRED',
        'FAILED', 'UNKNOWN', 'UPDATE_PENDING', 'EXTENSION_PENDING', 'CANCEL_PENDING', 'CANCELLED'
    )),
    CONSTRAINT chk_gst_ewb_from_pin CHECK (from_pincode ~ '^[1-9][0-9]{5}$'),
    CONSTRAINT chk_gst_ewb_to_pin CHECK (to_pincode ~ '^[1-9][0-9]{5}$'),
    CONSTRAINT chk_gst_ewb_dist CHECK (distance_km >= 0),
    CONSTRAINT chk_gst_ewb_mode CHECK (trans_mode IS NULL OR trans_mode IN ('ROAD', 'RAIL', 'AIR', 'SHIP')),
    CONSTRAINT chk_gst_ewb_veh_type CHECK (vehicle_type IS NULL OR vehicle_type IN ('REGULAR', 'ODC'))
);

CREATE UNIQUE INDEX uq_gst_ewb_org_active_no ON gst_e_way_bill(organization_id, ewb_no) WHERE ewb_no IS NOT NULL;
CREATE INDEX idx_gst_ewb_org_status ON gst_e_way_bill(organization_id, status);

CREATE TABLE gst_e_way_bill_attempt (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    e_way_bill_id UUID NOT NULL,
    document_id UUID NOT NULL,
    operation_type VARCHAR(30) NOT NULL,
    idempotency_key VARCHAR(120),
    provider_code VARCHAR(50) NOT NULL,
    environment VARCHAR(20) NOT NULL,
    outcome VARCHAR(20) NOT NULL,
    simulated BOOLEAN NOT NULL DEFAULT TRUE,
    http_status INT,
    ewb_no VARCHAR(50),
    previous_vehicle_no VARCHAR(20),
    new_vehicle_no VARCHAR(20),
    previous_transporter_id VARCHAR(15),
    new_transporter_id VARCHAR(15),
    previous_valid_until TIMESTAMP WITH TIME ZONE,
    new_valid_until TIMESTAMP WITH TIME ZONE,
    error_code VARCHAR(100),
    error_message VARCHAR(1000),
    redacted_request TEXT,
    redacted_response TEXT,
    actor_user_id UUID,
    actor_email VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ewb_att_ewb FOREIGN KEY (organization_id, e_way_bill_id)
        REFERENCES gst_e_way_bill(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_ewb_att_doc FOREIGN KEY (organization_id, document_id)
        REFERENCES gst_document(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_gst_ewb_att_op CHECK (operation_type IN (
        'GENERATE_EWB', 'GENERATE_EWB_BY_IRN', 'UPDATE_VEHICLE',
        'UPDATE_TRANSPORTER', 'EXTEND_EWB', 'GET_EWB', 'CANCEL_EWB'
    )),
    CONSTRAINT chk_gst_ewb_att_env CHECK (environment IN ('MOCK', 'SANDBOX', 'PRODUCTION')),
    CONSTRAINT chk_gst_ewb_att_outcome CHECK (outcome IN ('PENDING', 'SUCCESS', 'FAILURE', 'UNKNOWN'))
);

CREATE UNIQUE INDEX uq_gst_ewb_att_idem
    ON gst_e_way_bill_attempt(organization_id, document_id, operation_type, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE INDEX idx_gst_ewb_att_org_doc ON gst_e_way_bill_attempt(organization_id, document_id, created_at DESC);
