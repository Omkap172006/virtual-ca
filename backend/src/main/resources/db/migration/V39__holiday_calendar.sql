-- Stage 15C: Holiday Calendars & Leave Ledger Duplicate Protection

CREATE TABLE holiday_calendar (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    code            VARCHAR(50) NOT NULL,
    name            VARCHAR(150) NOT NULL,
    description     VARCHAR(500),
    location        VARCHAR(150),
    department_id   UUID,
    effective_from  DATE NOT NULL DEFAULT CURRENT_DATE,
    effective_to    DATE,
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_by      UUID,
    updated_by      UUID,
    version         BIGINT NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_hol_cal_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_hol_cal_org_code UNIQUE (organization_id, code),
    CONSTRAINT fk_hol_cal_dept FOREIGN KEY (organization_id, department_id)
        REFERENCES department (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_hol_cal_dates CHECK (effective_to IS NULL OR effective_to >= effective_from)
);

CREATE INDEX idx_hol_cal_org_active ON holiday_calendar (organization_id, active);

CREATE TABLE holiday_calendar_entry (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    calendar_id     UUID NOT NULL,
    holiday_date    DATE NOT NULL,
    holiday_name    VARCHAR(150) NOT NULL,
    holiday_type    VARCHAR(20) NOT NULL CHECK (holiday_type IN ('PUBLIC', 'OPTIONAL', 'COMPANY')),
    description     VARCHAR(500),
    created_by      UUID,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_hol_entry_org_cal_date UNIQUE (organization_id, calendar_id, holiday_date),
    CONSTRAINT fk_hol_entry_cal FOREIGN KEY (organization_id, calendar_id)
        REFERENCES holiday_calendar (organization_id, id) ON DELETE CASCADE
);

CREATE INDEX idx_hol_entry_org_date ON holiday_calendar_entry (organization_id, holiday_date);

-- Prevent duplicate DEBIT or REVERSAL transactions for the same leave application
CREATE UNIQUE INDEX uq_leave_tx_debit_app
    ON leave_balance_transaction (organization_id, leave_balance_id, reference_id)
    WHERE transaction_type = 'DEBIT' AND reference_id IS NOT NULL;

CREATE UNIQUE INDEX uq_leave_tx_reversal_app
    ON leave_balance_transaction (organization_id, leave_balance_id, reference_id)
    WHERE transaction_type = 'REVERSAL' AND reference_id IS NOT NULL;
