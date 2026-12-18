-- Stage 13D: Payroll Periods, Runs, Employee Items & Component Calculations

CREATE TABLE payroll_period (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    period_name VARCHAR(100) NOT NULL,
    payroll_year INT NOT NULL,
    payroll_month INT NOT NULL,
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    version BIGINT NOT NULL DEFAULT 0,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_payroll_period_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_payroll_period_org_ym UNIQUE (organization_id, payroll_year, payroll_month),
    CONSTRAINT chk_payroll_period_month CHECK (payroll_month BETWEEN 1 AND 12),
    CONSTRAINT chk_payroll_period_dates CHECK (period_end >= period_start),
    CONSTRAINT chk_payroll_period_status CHECK (status IN ('OPEN', 'CLOSED'))
);

CREATE INDEX idx_payroll_period_org_dates ON payroll_period(organization_id, period_start DESC);

CREATE TABLE payroll_run (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    payroll_period_id UUID NOT NULL,
    run_number INT NOT NULL DEFAULT 1,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    employee_count INT NOT NULL DEFAULT 0,
    failed_count INT NOT NULL DEFAULT 0,
    total_earnings NUMERIC(19,4) NOT NULL DEFAULT 0,
    total_deductions NUMERIC(19,4) NOT NULL DEFAULT 0,
    total_employer_contributions NUMERIC(19,4) NOT NULL DEFAULT 0,
    total_net_payable NUMERIC(19,4) NOT NULL DEFAULT 0,
    total_taxable_earnings NUMERIC(19,4) NOT NULL DEFAULT 0,
    rejection_reason VARCHAR(500),
    cancellation_reason VARCHAR(500),
    created_by UUID,
    calculated_by UUID,
    calculated_at TIMESTAMP WITH TIME ZONE,
    submitted_by UUID,
    submitted_at TIMESTAMP WITH TIME ZONE,
    approved_by UUID,
    approved_at TIMESTAMP WITH TIME ZONE,
    finalized_by UUID,
    finalized_at TIMESTAMP WITH TIME ZONE,
    cancelled_by UUID,
    cancelled_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_payroll_run_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_payroll_run_period_num UNIQUE (organization_id, payroll_period_id, run_number),
    CONSTRAINT fk_payroll_run_period FOREIGN KEY (organization_id, payroll_period_id)
        REFERENCES payroll_period(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_payroll_run_status CHECK (status IN (
        'DRAFT', 'CALCULATED', 'SUBMITTED', 'APPROVED', 'FINALIZED', 'CANCELLED'
    ))
);

CREATE UNIQUE INDEX uq_payroll_run_active_period ON payroll_run(organization_id, payroll_period_id)
    WHERE status <> 'CANCELLED';
CREATE INDEX idx_payroll_run_org_status ON payroll_run(organization_id, status);

CREATE TABLE payroll_run_item (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    payroll_run_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    employee_code_snapshot VARCHAR(50) NOT NULL,
    employee_name_snapshot VARCHAR(255) NOT NULL,
    primary_assignment_id UUID,
    salary_structure_id UUID,
    structure_code_snapshot VARCHAR(50),
    eligible_days INT NOT NULL DEFAULT 0,
    total_period_days INT NOT NULL DEFAULT 0,
    total_earnings NUMERIC(19,4) NOT NULL DEFAULT 0,
    total_deductions NUMERIC(19,4) NOT NULL DEFAULT 0,
    total_employer_contributions NUMERIC(19,4) NOT NULL DEFAULT 0,
    net_payable NUMERIC(19,4) NOT NULL DEFAULT 0,
    taxable_earnings NUMERIC(19,4) NOT NULL DEFAULT 0,
    calculation_status VARCHAR(20) NOT NULL,
    error_message VARCHAR(1000),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_payroll_item_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_payroll_item_run_emp UNIQUE (organization_id, payroll_run_id, employee_id),
    CONSTRAINT fk_payroll_item_run FOREIGN KEY (organization_id, payroll_run_id)
        REFERENCES payroll_run(organization_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_payroll_item_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_payroll_item_assign FOREIGN KEY (organization_id, primary_assignment_id)
        REFERENCES employee_salary_assignment(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_payroll_item_status CHECK (calculation_status IN ('CALCULATED', 'FAILED'))
);

CREATE INDEX idx_payroll_item_run ON payroll_run_item(organization_id, payroll_run_id);

CREATE TABLE payroll_run_item_line (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    payroll_run_item_id UUID NOT NULL,
    assignment_id UUID NOT NULL,
    segment_start DATE NOT NULL,
    segment_end DATE NOT NULL,
    segment_days INT NOT NULL,
    salary_component_id UUID NOT NULL,
    component_code VARCHAR(50) NOT NULL,
    component_name VARCHAR(150) NOT NULL,
    category VARCHAR(30) NOT NULL,
    calculation_method VARCHAR(30) NOT NULL,
    taxable BOOLEAN NOT NULL DEFAULT TRUE,
    configured_amount NUMERIC(19,4),
    configured_percentage NUMERIC(7,4),
    calculated_amount NUMERIC(19,4) NOT NULL DEFAULT 0,
    gl_account_id UUID,
    display_order INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_payroll_line_seg_comp UNIQUE (organization_id, payroll_run_item_id, segment_start, salary_component_id),
    CONSTRAINT fk_payroll_line_item FOREIGN KEY (organization_id, payroll_run_item_id)
        REFERENCES payroll_run_item(organization_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_payroll_line_assign FOREIGN KEY (organization_id, assignment_id)
        REFERENCES employee_salary_assignment(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_payroll_line_seg CHECK (segment_end >= segment_start AND segment_days > 0),
    CONSTRAINT chk_payroll_line_cat CHECK (category IN ('EARNING', 'DEDUCTION', 'EMPLOYER_CONTRIBUTION')),
    CONSTRAINT chk_payroll_line_method CHECK (calculation_method IN ('FIXED', 'PERCENT_OF_BASIC'))
);

CREATE INDEX idx_payroll_line_item ON payroll_run_item_line(organization_id, payroll_run_item_id);
