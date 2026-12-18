-- Stage 15D Closure (A2) & Stage 15E: Optional Holiday Selections, Immutable Attendance Corrections & CSV Import Tracking

-- Enable composite tenant-safe FK referencing holiday_calendar_entry
ALTER TABLE holiday_calendar_entry
    ADD CONSTRAINT uq_hol_entry_org_id UNIQUE (organization_id, id);

CREATE TABLE optional_holiday_selection (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id   UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    employee_id       UUID NOT NULL,
    holiday_entry_id  UUID NOT NULL,
    holiday_date      DATE NOT NULL,
    status            VARCHAR(20) NOT NULL DEFAULT 'REQUESTED'
        CHECK (status IN ('REQUESTED', 'APPROVED', 'REJECTED', 'CANCELLED')),
    remarks           VARCHAR(500),
    decided_by        UUID,
    decided_at        TIMESTAMPTZ,
    decision_reason   VARCHAR(500),
    created_by        UUID,
    version           BIGINT NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_opt_hol_sel_org_emp_entry UNIQUE (organization_id, employee_id, holiday_entry_id),
    CONSTRAINT fk_opt_hol_sel_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_opt_hol_sel_entry FOREIGN KEY (organization_id, holiday_entry_id)
        REFERENCES holiday_calendar_entry (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_opt_hol_sel_org_date ON optional_holiday_selection (organization_id, holiday_date, status);
CREATE INDEX idx_opt_hol_sel_emp ON optional_holiday_selection (organization_id, employee_id, holiday_date);

-- Immutable append-only attendance correction history
CREATE TABLE attendance_correction_history (
    id                               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id                  UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    attendance_record_id             UUID NOT NULL,
    employee_id                      UUID NOT NULL,
    attendance_date                  DATE NOT NULL,
    original_shift_id                UUID,
    original_status                  VARCHAR(20) NOT NULL CHECK (
        original_status IN ('PRESENT', 'ABSENT', 'HALF_DAY', 'PAID_LEAVE', 'UNPAID_LEAVE', 'HOLIDAY', 'WEEKLY_OFF')
    ),
    original_check_in_at             TIMESTAMPTZ,
    original_check_out_at            TIMESTAMPTZ,
    original_worked_minutes          INT NOT NULL DEFAULT 0,
    original_late_minutes            INT NOT NULL DEFAULT 0,
    original_early_departure_minutes INT NOT NULL DEFAULT 0,
    original_source                  VARCHAR(20) NOT NULL,
    original_remarks                 VARCHAR(500),
    corrected_shift_id               UUID,
    corrected_status                 VARCHAR(20) NOT NULL CHECK (
        corrected_status IN ('PRESENT', 'ABSENT', 'HALF_DAY', 'PAID_LEAVE', 'UNPAID_LEAVE', 'HOLIDAY', 'WEEKLY_OFF')
    ),
    corrected_check_in_at            TIMESTAMPTZ,
    corrected_check_out_at           TIMESTAMPTZ,
    corrected_worked_minutes         INT NOT NULL DEFAULT 0,
    corrected_late_minutes           INT NOT NULL DEFAULT 0,
    corrected_early_departure_minutes INT NOT NULL DEFAULT 0,
    corrected_remarks                VARCHAR(500),
    reason                           VARCHAR(1000) NOT NULL,
    corrected_by                     UUID NOT NULL,
    corrected_by_email               VARCHAR(255),
    corrected_at                     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_att_corr_record FOREIGN KEY (organization_id, attendance_record_id)
        REFERENCES attendance_record (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_att_corr_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_att_corr_org_record ON attendance_correction_history (organization_id, attendance_record_id, corrected_at DESC);
CREATE INDEX idx_att_corr_org_date ON attendance_correction_history (organization_id, attendance_date DESC, corrected_at DESC);
CREATE INDEX idx_att_corr_org_emp ON attendance_correction_history (organization_id, employee_id, corrected_at DESC);

-- Bulk CSV attendance import batches
CREATE TABLE attendance_import_batch (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    file_name       VARCHAR(255) NOT NULL,
    file_hash       VARCHAR(64) NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'COMPLETED'
        CHECK (status IN ('PREVIEWED', 'COMPLETED', 'FAILED')),
    total_rows      INT NOT NULL DEFAULT 0 CHECK (total_rows >= 0),
    accepted_rows   INT NOT NULL DEFAULT 0 CHECK (accepted_rows >= 0),
    rejected_rows   INT NOT NULL DEFAULT 0 CHECK (rejected_rows >= 0),
    skipped_rows    INT NOT NULL DEFAULT 0 CHECK (skipped_rows >= 0),
    duplicate_rows  INT NOT NULL DEFAULT 0 CHECK (duplicate_rows >= 0),
    imported_by     UUID NOT NULL,
    imported_by_email VARCHAR(255),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_att_imp_batch_org_id UNIQUE (organization_id, id)
);

CREATE INDEX idx_att_imp_batch_org_created ON attendance_import_batch (organization_id, created_at DESC);
CREATE INDEX idx_att_imp_batch_org_hash ON attendance_import_batch (organization_id, file_hash);

-- Row-level tracking for CSV attendance imports
CREATE TABLE attendance_import_row (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id      UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    batch_id             UUID NOT NULL,
    row_number           INT NOT NULL CHECK (row_number > 0),
    employee_code        VARCHAR(100),
    attendance_date_raw  VARCHAR(50),
    status_raw           VARCHAR(50),
    shift_code_raw       VARCHAR(50),
    check_in_raw         VARCHAR(80),
    check_out_raw        VARCHAR(80),
    remarks_raw          VARCHAR(500),
    row_status           VARCHAR(20) NOT NULL
        CHECK (row_status IN ('ACCEPTED', 'REJECTED', 'SKIPPED', 'DUPLICATE')),
    error_message        VARCHAR(500),
    attendance_record_id UUID,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_att_imp_row_batch_num UNIQUE (organization_id, batch_id, row_number),
    CONSTRAINT fk_att_imp_row_batch FOREIGN KEY (organization_id, batch_id)
        REFERENCES attendance_import_batch (organization_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_att_imp_row_rec FOREIGN KEY (organization_id, attendance_record_id)
        REFERENCES attendance_record (organization_id, id) ON DELETE SET NULL
);

CREATE INDEX idx_att_imp_row_batch_status ON attendance_import_row (organization_id, batch_id, row_status);
