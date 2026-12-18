-- Stage 15B: Leave Management Foundation

CREATE TABLE leave_type (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id         UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    code                    VARCHAR(50) NOT NULL,
    name                    VARCHAR(150) NOT NULL,
    description             VARCHAR(500),
    is_paid                 BOOLEAN NOT NULL DEFAULT TRUE,
    allow_half_day          BOOLEAN NOT NULL DEFAULT TRUE,
    requires_approval       BOOLEAN NOT NULL DEFAULT TRUE,
    carry_forward_allowed   BOOLEAN NOT NULL DEFAULT FALSE,
    max_carry_forward_days  NUMERIC(7, 2) CHECK (max_carry_forward_days IS NULL OR max_carry_forward_days >= 0),
    encashable              BOOLEAN NOT NULL DEFAULT FALSE,
    allow_negative_balance  BOOLEAN NOT NULL DEFAULT FALSE,
    active                  BOOLEAN NOT NULL DEFAULT TRUE,
    created_by              UUID,
    updated_by              UUID,
    version                 BIGINT NOT NULL DEFAULT 0,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_leave_type_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_leave_type_org_code UNIQUE (organization_id, code)
);

CREATE INDEX idx_leave_type_org_active ON leave_type (organization_id, active);

CREATE TABLE leave_policy (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id         UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    leave_type_id           UUID NOT NULL,
    policy_name             VARCHAR(150) NOT NULL,
    effective_from          DATE NOT NULL,
    effective_to            DATE,
    annual_entitlement_days NUMERIC(7, 2) NOT NULL CHECK (annual_entitlement_days >= 0),
    accrual_frequency       VARCHAR(20) NOT NULL DEFAULT 'ANNUAL'
        CHECK (accrual_frequency IN ('ANNUAL', 'MONTHLY', 'QUARTERLY', 'NONE')),
    max_consecutive_days    NUMERIC(7, 2) CHECK (max_consecutive_days IS NULL OR max_consecutive_days > 0),
    employment_type         VARCHAR(20)
        CHECK (employment_type IS NULL OR employment_type IN ('FULL_TIME', 'PART_TIME', 'CONTRACT', 'INTERN')),
    department_id           UUID,
    carry_forward_allowed   BOOLEAN NOT NULL DEFAULT FALSE,
    max_carry_forward_days  NUMERIC(7, 2) CHECK (max_carry_forward_days IS NULL OR max_carry_forward_days >= 0),
    active                  BOOLEAN NOT NULL DEFAULT TRUE,
    created_by              UUID,
    updated_by              UUID,
    version                 BIGINT NOT NULL DEFAULT 0,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_leave_policy_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_leave_policy_type FOREIGN KEY (organization_id, leave_type_id)
        REFERENCES leave_type (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_leave_policy_dept FOREIGN KEY (organization_id, department_id)
        REFERENCES department (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_leave_policy_dates CHECK (effective_to IS NULL OR effective_to >= effective_from)
);

CREATE INDEX idx_leave_policy_org_type ON leave_policy (organization_id, leave_type_id, effective_from);

CREATE TABLE leave_balance (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    employee_id     UUID NOT NULL,
    leave_type_id   UUID NOT NULL,
    leave_year      INT NOT NULL CHECK (leave_year BETWEEN 2000 AND 2100),
    opening_balance NUMERIC(7, 2) NOT NULL DEFAULT 0 CHECK (opening_balance >= 0),
    accrued_days    NUMERIC(7, 2) NOT NULL DEFAULT 0 CHECK (accrued_days >= 0),
    used_days       NUMERIC(7, 2) NOT NULL DEFAULT 0 CHECK (used_days >= 0),
    pending_days    NUMERIC(7, 2) NOT NULL DEFAULT 0 CHECK (pending_days >= 0),
    lapsed_days     NUMERIC(7, 2) NOT NULL DEFAULT 0 CHECK (lapsed_days >= 0),
    closing_balance NUMERIC(7, 2) NOT NULL DEFAULT 0,
    version         BIGINT NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_leave_bal_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_leave_bal_emp_type_year UNIQUE (organization_id, employee_id, leave_type_id, leave_year),
    CONSTRAINT fk_leave_bal_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_leave_bal_type FOREIGN KEY (organization_id, leave_type_id)
        REFERENCES leave_type (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_leave_bal_emp_year ON leave_balance (organization_id, employee_id, leave_year);

CREATE TABLE leave_balance_transaction (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id  UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    leave_balance_id UUID NOT NULL,
    employee_id      UUID NOT NULL,
    leave_type_id    UUID NOT NULL,
    leave_year       INT NOT NULL CHECK (leave_year BETWEEN 2000 AND 2100),
    transaction_type VARCHAR(20) NOT NULL CHECK (
        transaction_type IN ('OPENING', 'ACCRUAL', 'DEBIT', 'REVERSAL', 'ADJUSTMENT', 'CARRY_FORWARD', 'LAPSE')
    ),
    days             NUMERIC(7, 2) NOT NULL,
    reference_type   VARCHAR(50),
    reference_id     VARCHAR(100),
    remarks          VARCHAR(500),
    created_by       UUID,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_leave_tx_bal FOREIGN KEY (organization_id, leave_balance_id)
        REFERENCES leave_balance (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_leave_tx_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_leave_tx_type FOREIGN KEY (organization_id, leave_type_id)
        REFERENCES leave_type (organization_id, id) ON DELETE RESTRICT
);

CREATE UNIQUE INDEX uq_leave_tx_opening
    ON leave_balance_transaction (organization_id, leave_balance_id)
    WHERE transaction_type = 'OPENING';
CREATE UNIQUE INDEX uq_leave_tx_accrual_ref
    ON leave_balance_transaction (organization_id, leave_balance_id, reference_id)
    WHERE transaction_type = 'ACCRUAL' AND reference_id IS NOT NULL;
CREATE INDEX idx_leave_tx_bal_created ON leave_balance_transaction (organization_id, leave_balance_id, created_at DESC);

CREATE TABLE leave_application (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id     UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    employee_id         UUID NOT NULL,
    leave_type_id       UUID NOT NULL,
    application_number  VARCHAR(50) NOT NULL,
    start_date          DATE NOT NULL,
    end_date            DATE NOT NULL,
    start_session       VARCHAR(20) NOT NULL DEFAULT 'FULL'
        CHECK (start_session IN ('FULL', 'FIRST_HALF', 'SECOND_HALF')),
    end_session         VARCHAR(20) NOT NULL DEFAULT 'FULL'
        CHECK (end_session IN ('FULL', 'FIRST_HALF', 'SECOND_HALF')),
    total_days          NUMERIC(7, 2) NOT NULL CHECK (total_days > 0),
    reason              VARCHAR(1000),
    status              VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (status IN ('DRAFT', 'SUBMITTED', 'APPROVED', 'REJECTED', 'CANCELLED')),
    submitted_at        TIMESTAMPTZ,
    approved_by         UUID,
    approved_at         TIMESTAMPTZ,
    rejected_by         UUID,
    rejected_at         TIMESTAMPTZ,
    rejection_reason    VARCHAR(500),
    cancelled_by        UUID,
    cancelled_at        TIMESTAMPTZ,
    cancellation_reason VARCHAR(500),
    created_by          UUID,
    version             BIGINT NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_leave_app_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_leave_app_number UNIQUE (organization_id, application_number),
    CONSTRAINT fk_leave_app_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_leave_app_type FOREIGN KEY (organization_id, leave_type_id)
        REFERENCES leave_type (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_leave_app_dates CHECK (end_date >= start_date)
);

CREATE INDEX idx_leave_app_org_status ON leave_application (organization_id, status, start_date DESC);
CREATE INDEX idx_leave_app_emp_dates ON leave_application (organization_id, employee_id, start_date, end_date);
