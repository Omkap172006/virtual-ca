-- Stage 15D: Work Shifts, Shift Assignments & Daily Attendance Foundation

CREATE TABLE work_shift (
    id                               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id                  UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    code                             VARCHAR(50) NOT NULL,
    name                             VARCHAR(150) NOT NULL,
    description                      VARCHAR(500),
    start_time                       TIME NOT NULL,
    end_time                         TIME NOT NULL,
    is_overnight                     BOOLEAN NOT NULL DEFAULT FALSE,
    timezone                         VARCHAR(64) NOT NULL,
    grace_period_minutes             INT NOT NULL DEFAULT 0 CHECK (grace_period_minutes >= 0 AND grace_period_minutes <= 240),
    early_departure_threshold_minutes INT NOT NULL DEFAULT 0 CHECK (early_departure_threshold_minutes >= 0 AND early_departure_threshold_minutes <= 240),
    full_day_min_minutes             INT NOT NULL CHECK (full_day_min_minutes > 0 AND full_day_min_minutes <= 1440),
    half_day_min_minutes             INT NOT NULL CHECK (half_day_min_minutes > 0 AND half_day_min_minutes <= full_day_min_minutes),
    weekly_off_days                  VARCHAR(64) NOT NULL DEFAULT '',
    active                           BOOLEAN NOT NULL DEFAULT TRUE,
    created_by                       UUID,
    updated_by                       UUID,
    version                          BIGINT NOT NULL DEFAULT 0,
    created_at                       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at                       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_work_shift_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_work_shift_org_code UNIQUE (organization_id, code),
    CONSTRAINT chk_work_shift_times CHECK (is_overnight = TRUE OR end_time > start_time),
    CONSTRAINT chk_work_shift_overnight_times CHECK (is_overnight = FALSE OR end_time <> start_time)
);

CREATE INDEX idx_work_shift_org_active ON work_shift (organization_id, active);

CREATE TABLE employee_shift_assignment (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    employee_id     UUID NOT NULL,
    shift_id        UUID NOT NULL,
    effective_from  DATE NOT NULL,
    effective_to    DATE,
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    remarks         VARCHAR(500),
    created_by      UUID,
    updated_by      UUID,
    version         BIGINT NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_emp_shift_assign_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_emp_shift_assign_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_emp_shift_assign_shift FOREIGN KEY (organization_id, shift_id)
        REFERENCES work_shift (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_emp_shift_assign_dates CHECK (effective_to IS NULL OR effective_to >= effective_from)
);

CREATE INDEX idx_emp_shift_assign_emp_dates
    ON employee_shift_assignment (organization_id, employee_id, active, effective_from, effective_to);

CREATE TABLE attendance_record (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id         UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    employee_id             UUID NOT NULL,
    attendance_date         DATE NOT NULL,
    shift_id                UUID,
    status                  VARCHAR(20) NOT NULL CHECK (
        status IN ('PRESENT', 'ABSENT', 'HALF_DAY', 'PAID_LEAVE', 'UNPAID_LEAVE', 'HOLIDAY', 'WEEKLY_OFF')
    ),
    check_in_at             TIMESTAMPTZ,
    check_out_at            TIMESTAMPTZ,
    worked_minutes          INT NOT NULL DEFAULT 0 CHECK (worked_minutes >= 0 AND worked_minutes <= 1440),
    late_minutes            INT NOT NULL DEFAULT 0 CHECK (late_minutes >= 0 AND late_minutes <= 1440),
    early_departure_minutes INT NOT NULL DEFAULT 0 CHECK (early_departure_minutes >= 0 AND early_departure_minutes <= 1440),
    source                  VARCHAR(20) NOT NULL DEFAULT 'MANUAL' CHECK (
        source IN ('MANUAL', 'LEAVE_SYNC', 'EXTERNAL')
    ),
    source_reference_id     UUID,
    remarks                 VARCHAR(500),
    payroll_run_id          UUID,
    created_by              UUID,
    updated_by              UUID,
    version                 BIGINT NOT NULL DEFAULT 0,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_attendance_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_attendance_emp_date UNIQUE (organization_id, employee_id, attendance_date),
    CONSTRAINT fk_attendance_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_attendance_shift FOREIGN KEY (organization_id, shift_id)
        REFERENCES work_shift (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_attendance_timestamps CHECK (check_in_at IS NULL OR check_out_at IS NULL OR check_out_at >= check_in_at)
);

CREATE INDEX idx_attendance_org_date ON attendance_record (organization_id, attendance_date);
CREATE INDEX idx_attendance_emp_date ON attendance_record (organization_id, employee_id, attendance_date DESC);
CREATE INDEX idx_attendance_org_status ON attendance_record (organization_id, status, attendance_date);
