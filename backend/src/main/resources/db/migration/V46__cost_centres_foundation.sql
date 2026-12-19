-- Stage 17B: Cost Centre Foundation & Management
-- V1-V45 remain immutable.

CREATE TABLE cost_centre (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    code            VARCHAR(50) NOT NULL,
    name            VARCHAR(150) NOT NULL,
    description     VARCHAR(500),
    parent_id       UUID,
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_by      UUID,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_cost_centre_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_cost_centre_org_code UNIQUE (organization_id, code),
    CONSTRAINT fk_cost_centre_parent FOREIGN KEY (organization_id, parent_id)
        REFERENCES cost_centre (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_cost_centre_not_self_parent CHECK (parent_id IS NULL OR parent_id <> id)
);

CREATE INDEX idx_cost_centre_org_active ON cost_centre (organization_id, is_active);
CREATE INDEX idx_cost_centre_org_parent ON cost_centre (organization_id, parent_id);
