-- Stage 16B: Financial Period-Close Checklist Engine & Database Foundation
-- V1-V43 remain immutable.

-- Enable composite tenant-safe FKs referencing financial_year and accounting_period
ALTER TABLE financial_year
    ADD CONSTRAINT uq_fy_org_id UNIQUE (organization_id, id);

ALTER TABLE accounting_period
    ADD CONSTRAINT uq_period_org_id UNIQUE (organization_id, id);

CREATE TABLE period_close_checklist (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id      UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    financial_year_id    UUID NOT NULL,
    accounting_period_id UUID NOT NULL,
    status               VARCHAR(20) NOT NULL DEFAULT 'GENERATED'
        CHECK (status IN ('GENERATED', 'IN_PROGRESS', 'READY', 'BLOCKED')),
    generated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_evaluated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    generated_by         UUID,
    version              BIGINT NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_pc_checklist_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_pc_checklist_org_period UNIQUE (organization_id, accounting_period_id),
    CONSTRAINT fk_pc_checklist_fy FOREIGN KEY (organization_id, financial_year_id)
        REFERENCES financial_year (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_pc_checklist_period FOREIGN KEY (organization_id, accounting_period_id)
        REFERENCES accounting_period (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_pc_checklist_org_fy ON period_close_checklist (organization_id, financial_year_id);
CREATE INDEX idx_pc_checklist_org_status ON period_close_checklist (organization_id, status);

CREATE TABLE period_close_item (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id        UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    checklist_id           UUID NOT NULL,
    check_code             VARCHAR(64) NOT NULL,
    title                  VARCHAR(200) NOT NULL,
    description            VARCHAR(1000),
    category               VARCHAR(40) NOT NULL,
    severity               VARCHAR(20) NOT NULL CHECK (severity IN ('BLOCKER', 'WARNING', 'INFO')),
    status                 VARCHAR(20) NOT NULL CHECK (status IN ('PASS', 'FAIL', 'WARNING', 'ACKNOWLEDGED')),
    affected_record_count  INT NOT NULL DEFAULT 0 CHECK (affected_record_count >= 0),
    evaluation_details     VARCHAR(2000),
    evaluated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    acknowledged_by        UUID,
    acknowledged_at        TIMESTAMPTZ,
    acknowledgement_reason VARCHAR(1000),
    created_at             TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_pc_item_org_checklist_code UNIQUE (organization_id, checklist_id, check_code),
    CONSTRAINT fk_pc_item_checklist FOREIGN KEY (organization_id, checklist_id)
        REFERENCES period_close_checklist (organization_id, id) ON DELETE CASCADE
);

CREATE INDEX idx_pc_item_checklist ON period_close_item (organization_id, checklist_id, category);
CREATE INDEX idx_pc_item_severity_status ON period_close_item (organization_id, severity, status);

-- Foundation table for Stage 16C (reopen workflow intentionally deferred to Stage 16C)
CREATE TABLE period_reopen_log (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id      UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    accounting_period_id UUID NOT NULL,
    reopened_by          UUID NOT NULL,
    reason               VARCHAR(1000) NOT NULL,
    reopened_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_pc_reopen_period FOREIGN KEY (organization_id, accounting_period_id)
        REFERENCES accounting_period (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_pc_reopen_org_period ON period_reopen_log (organization_id, accounting_period_id, reopened_at DESC);
