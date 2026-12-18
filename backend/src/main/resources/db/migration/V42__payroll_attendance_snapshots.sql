-- Stage 15F: Payroll Attendance Policy & Immutable Attendance Snapshots

CREATE TABLE payroll_attendance_policy (
    id                           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id              UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    enabled                      BOOLEAN NOT NULL DEFAULT FALSE,
    deduct_unpaid_leave          BOOLEAN NOT NULL DEFAULT TRUE,
    deduct_absent                BOOLEAN NOT NULL DEFAULT TRUE,
    half_day_lop_factor          NUMERIC(4, 2) NOT NULL DEFAULT 0.50
        CHECK (half_day_lop_factor >= 0 AND half_day_lop_factor <= 1),
    missing_attendance_treatment VARCHAR(20) NOT NULL DEFAULT 'IGNORE'
        CHECK (missing_attendance_treatment IN ('IGNORE', 'WARN_ONLY', 'TREAT_AS_ABSENT')),
    version                      BIGINT NOT NULL DEFAULT 0,
    updated_by                   UUID,
    created_at                   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at                   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_payroll_att_policy_org UNIQUE (organization_id)
);

CREATE TABLE payroll_attendance_snapshot (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id       UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    payroll_run_id        UUID NOT NULL,
    employee_id           UUID NOT NULL,
    payroll_period_id     UUID NOT NULL,
    range_start           DATE NOT NULL,
    range_end             DATE NOT NULL,
    total_period_days     INT NOT NULL CHECK (total_period_days > 0),
    eligible_days         INT NOT NULL CHECK (eligible_days >= 0),
    present_days          NUMERIC(7, 2) NOT NULL DEFAULT 0,
    absent_days           NUMERIC(7, 2) NOT NULL DEFAULT 0,
    paid_leave_days       NUMERIC(7, 2) NOT NULL DEFAULT 0,
    unpaid_leave_days     NUMERIC(7, 2) NOT NULL DEFAULT 0,
    half_days             NUMERIC(7, 2) NOT NULL DEFAULT 0,
    holiday_days          NUMERIC(7, 2) NOT NULL DEFAULT 0,
    weekly_off_days       NUMERIC(7, 2) NOT NULL DEFAULT 0,
    missing_days          NUMERIC(7, 2) NOT NULL DEFAULT 0,
    lop_days              NUMERIC(7, 2) NOT NULL DEFAULT 0 CHECK (lop_days >= 0),
    gross_before_lop      NUMERIC(19, 4) NOT NULL DEFAULT 0,
    lop_amount            NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (lop_amount >= 0),
    gross_after_lop       NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (gross_after_lop >= 0),
    policy_enabled        BOOLEAN NOT NULL DEFAULT FALSE,
    policy_version        BIGINT NOT NULL DEFAULT 0,
    missing_treatment     VARCHAR(20) NOT NULL DEFAULT 'IGNORE',
    half_day_factor       NUMERIC(4, 2) NOT NULL DEFAULT 0.50,
    warnings              VARCHAR(1000),
    locked                BOOLEAN NOT NULL DEFAULT FALSE,
    locked_at             TIMESTAMPTZ,
    calculated_by         UUID,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_pay_att_snap_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_pay_att_snap_run_emp UNIQUE (organization_id, payroll_run_id, employee_id),
    CONSTRAINT fk_pay_att_snap_run FOREIGN KEY (organization_id, payroll_run_id)
        REFERENCES payroll_run (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_pay_att_snap_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_pay_att_snap_period FOREIGN KEY (organization_id, payroll_period_id)
        REFERENCES payroll_period (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_pay_att_snap_dates CHECK (range_end >= range_start)
);

CREATE INDEX idx_pay_att_snap_run ON payroll_attendance_snapshot (organization_id, payroll_run_id);
CREATE INDEX idx_pay_att_snap_emp ON payroll_attendance_snapshot (organization_id, employee_id, range_start DESC);
