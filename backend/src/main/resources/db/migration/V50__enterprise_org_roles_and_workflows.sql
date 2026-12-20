-- Stage 18C: Enterprise Organization Management, Invitations, Ownership Transfer, Custom Roles & Approval Workflows

CREATE TABLE IF NOT EXISTS organization_role (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    role_code VARCHAR(50) NOT NULL,
    role_name VARCHAR(120) NOT NULL,
    description TEXT,
    is_system BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by_user_id UUID REFERENCES app_user(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_org_role_org_lower_code
    ON organization_role (organization_id, LOWER(role_code));
CREATE INDEX IF NOT EXISTS idx_org_role_org ON organization_role (organization_id);

CREATE TABLE IF NOT EXISTS organization_role_permission (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    role_id UUID NOT NULL REFERENCES organization_role(id) ON DELETE CASCADE,
    permission_code VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_org_role_permission UNIQUE (role_id, permission_code)
);
CREATE INDEX IF NOT EXISTS idx_org_role_perm_role ON organization_role_permission (role_id);

CREATE TABLE IF NOT EXISTS organization_role_audit (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    role_id UUID REFERENCES organization_role(id),
    action VARCHAR(50) NOT NULL,
    actor_user_id UUID,
    details TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_org_role_audit_org ON organization_role_audit (organization_id, created_at DESC);

ALTER TABLE organization_member
    ADD COLUMN IF NOT EXISTS custom_role_id UUID REFERENCES organization_role(id);

CREATE TABLE IF NOT EXISTS organization_invitation (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    email VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL,
    custom_role_id UUID REFERENCES organization_role(id),
    token_hash VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL,
    invited_by_user_id UUID NOT NULL REFERENCES app_user(id),
    accepted_by_user_id UUID REFERENCES app_user(id),
    expires_at TIMESTAMPTZ NOT NULL,
    accepted_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_org_invitation_token_hash UNIQUE (token_hash),
    CONSTRAINT chk_org_invitation_no_owner CHECK (UPPER(role) <> 'OWNER'),
    CONSTRAINT chk_org_invitation_status CHECK (status IN ('PENDING', 'ACCEPTED', 'REVOKED', 'EXPIRED'))
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_org_invitation_pending_email
    ON organization_invitation (organization_id, LOWER(email))
    WHERE status = 'PENDING';
CREATE INDEX IF NOT EXISTS idx_org_invitation_org ON organization_invitation (organization_id, status);

CREATE TABLE IF NOT EXISTS organization_ownership_transfer (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    from_owner_user_id UUID NOT NULL REFERENCES app_user(id),
    to_owner_user_id UUID NOT NULL REFERENCES app_user(id),
    previous_owner_new_role VARCHAR(50) NOT NULL DEFAULT 'ADMIN',
    token_hash VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    decided_at TIMESTAMPTZ,
    decision_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_org_transfer_token_hash UNIQUE (token_hash),
    CONSTRAINT chk_org_transfer_prev_role CHECK (previous_owner_new_role IN ('ADMIN', 'MEMBER')),
    CONSTRAINT chk_org_transfer_status CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'EXPIRED'))
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_org_transfer_pending_org
    ON organization_ownership_transfer (organization_id)
    WHERE status = 'PENDING';

CREATE TABLE IF NOT EXISTS approval_workflow_definition (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    module_code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    version_number INT NOT NULL DEFAULT 1,
    min_amount NUMERIC(19, 4),
    max_amount NUMERIC(19, 4),
    prevent_self_approval BOOLEAN NOT NULL DEFAULT TRUE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by_user_id UUID REFERENCES app_user(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_wf_def_org_module ON approval_workflow_definition (organization_id, module_code, is_active);

CREATE TABLE IF NOT EXISTS approval_workflow_step (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    workflow_definition_id UUID NOT NULL REFERENCES approval_workflow_definition(id) ON DELETE CASCADE,
    step_order INT NOT NULL,
    step_name VARCHAR(120) NOT NULL,
    approver_role VARCHAR(50),
    approver_user_id UUID REFERENCES app_user(id),
    CONSTRAINT uq_wf_step_def_order UNIQUE (workflow_definition_id, step_order)
);

CREATE TABLE IF NOT EXISTS approval_workflow_instance (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    workflow_definition_id UUID NOT NULL REFERENCES approval_workflow_definition(id),
    workflow_version INT NOT NULL,
    module_code VARCHAR(50) NOT NULL,
    entity_id UUID NOT NULL,
    entity_ref VARCHAR(120),
    amount NUMERIC(19, 4),
    requested_by_user_id UUID NOT NULL REFERENCES app_user(id),
    current_step_order INT NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_wf_instance_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'RETURNED', 'CANCELLED'))
);
CREATE INDEX IF NOT EXISTS idx_wf_inst_org_status ON approval_workflow_instance (organization_id, status);

CREATE TABLE IF NOT EXISTS approval_workflow_action (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    workflow_instance_id UUID NOT NULL REFERENCES approval_workflow_instance(id) ON DELETE CASCADE,
    step_order INT NOT NULL,
    action VARCHAR(30) NOT NULL,
    actor_user_id UUID NOT NULL REFERENCES app_user(id),
    reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_wf_action_type CHECK (action IN ('SUBMITTED', 'APPROVED', 'REJECTED', 'RETURNED', 'CANCELLED'))
);
CREATE INDEX IF NOT EXISTS idx_wf_action_inst ON approval_workflow_action (workflow_instance_id, created_at);
