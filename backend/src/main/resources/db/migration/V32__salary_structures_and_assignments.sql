-- Stage 13C: Salary Components, Structures & Effective-Dated Assignments

CREATE TABLE salary_component (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    category VARCHAR(30) NOT NULL,
    calculation_method VARCHAR(30) NOT NULL,
    default_amount NUMERIC(19,4),
    default_percentage NUMERIC(7,4),
    taxable BOOLEAN NOT NULL DEFAULT TRUE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    gl_account_id UUID,
    version BIGINT NOT NULL DEFAULT 0,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sal_comp_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_sal_comp_org_code UNIQUE (organization_id, code),
    CONSTRAINT fk_sal_comp_gl FOREIGN KEY (organization_id, gl_account_id)
        REFERENCES chart_of_accounts(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_sal_comp_cat CHECK (category IN ('EARNING', 'DEDUCTION', 'EMPLOYER_CONTRIBUTION')),
    CONSTRAINT chk_sal_comp_method CHECK (calculation_method IN ('FIXED', 'PERCENT_OF_BASIC')),
    CONSTRAINT chk_sal_comp_amt CHECK (default_amount IS NULL OR default_amount >= 0),
    CONSTRAINT chk_sal_comp_pct CHECK (default_percentage IS NULL OR (default_percentage >= 0 AND default_percentage <= 100))
);

CREATE INDEX idx_sal_comp_org_active ON salary_component(organization_id, active);

CREATE TABLE salary_structure (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sal_struct_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_sal_struct_org_code UNIQUE (organization_id, code)
);

CREATE INDEX idx_sal_struct_org_active ON salary_structure(organization_id, active);

CREATE TABLE salary_structure_line (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    salary_structure_id UUID NOT NULL,
    salary_component_id UUID NOT NULL,
    calculation_method VARCHAR(30) NOT NULL,
    amount NUMERIC(19,4),
    percentage NUMERIC(7,4),
    display_order INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sal_struct_line_comp UNIQUE (organization_id, salary_structure_id, salary_component_id),
    CONSTRAINT fk_sal_line_struct FOREIGN KEY (organization_id, salary_structure_id)
        REFERENCES salary_structure(organization_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_sal_line_comp FOREIGN KEY (organization_id, salary_component_id)
        REFERENCES salary_component(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_sal_line_method CHECK (calculation_method IN ('FIXED', 'PERCENT_OF_BASIC')),
    CONSTRAINT chk_sal_line_amt CHECK (amount IS NULL OR amount >= 0),
    CONSTRAINT chk_sal_line_pct CHECK (percentage IS NULL OR (percentage >= 0 AND percentage <= 100)),
    CONSTRAINT chk_sal_line_order CHECK (display_order >= 0)
);

CREATE TABLE employee_salary_assignment (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    employee_id UUID NOT NULL,
    salary_structure_id UUID NOT NULL,
    structure_code_snapshot VARCHAR(50) NOT NULL,
    structure_name_snapshot VARCHAR(150) NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    notes VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_emp_sal_assign_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_emp_sal_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_emp_sal_struct FOREIGN KEY (organization_id, salary_structure_id)
        REFERENCES salary_structure(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_emp_sal_dates CHECK (effective_to IS NULL OR effective_to >= effective_from),
    CONSTRAINT chk_emp_sal_status CHECK (status IN ('ACTIVE', 'ENDED', 'CANCELLED'))
);

CREATE UNIQUE INDEX uq_emp_sal_assign_start ON employee_salary_assignment(organization_id, employee_id, effective_from)
    WHERE status <> 'CANCELLED';
CREATE INDEX idx_emp_sal_assign_emp ON employee_salary_assignment(organization_id, employee_id, effective_from DESC);

CREATE TABLE employee_salary_assignment_line (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    assignment_id UUID NOT NULL,
    salary_component_id UUID NOT NULL,
    component_code VARCHAR(50) NOT NULL,
    component_name VARCHAR(150) NOT NULL,
    category VARCHAR(30) NOT NULL,
    calculation_method VARCHAR(30) NOT NULL,
    taxable BOOLEAN NOT NULL DEFAULT TRUE,
    amount NUMERIC(19,4),
    percentage NUMERIC(7,4),
    display_order INT NOT NULL DEFAULT 1,
    gl_account_id UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_emp_sal_line_comp UNIQUE (organization_id, assignment_id, salary_component_id),
    CONSTRAINT fk_emp_sal_line_assign FOREIGN KEY (organization_id, assignment_id)
        REFERENCES employee_salary_assignment(organization_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_emp_sal_line_comp FOREIGN KEY (organization_id, salary_component_id)
        REFERENCES salary_component(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_emp_sal_line_gl FOREIGN KEY (organization_id, gl_account_id)
        REFERENCES chart_of_accounts(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_emp_sal_line_cat CHECK (category IN ('EARNING', 'DEDUCTION', 'EMPLOYER_CONTRIBUTION')),
    CONSTRAINT chk_emp_sal_line_method CHECK (calculation_method IN ('FIXED', 'PERCENT_OF_BASIC')),
    CONSTRAINT chk_emp_sal_line_amt CHECK (amount IS NULL OR amount >= 0),
    CONSTRAINT chk_emp_sal_line_pct CHECK (percentage IS NULL OR (percentage >= 0 AND percentage <= 100))
);
