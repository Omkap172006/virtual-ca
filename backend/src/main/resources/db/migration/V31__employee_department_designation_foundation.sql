-- Stage 13B: Employee, Department & Designation Foundation

CREATE TABLE department (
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
    CONSTRAINT uq_dept_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_dept_org_code UNIQUE (organization_id, code)
);

CREATE INDEX idx_dept_org_active ON department(organization_id, active);

CREATE TABLE designation (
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
    CONSTRAINT uq_desig_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_desig_org_code UNIQUE (organization_id, code)
);

CREATE INDEX idx_desig_org_active ON designation(organization_id, active);

CREATE TABLE employee (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    employee_code VARCHAR(50) NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    middle_name VARCHAR(100),
    last_name VARCHAR(100) NOT NULL,
    date_of_birth DATE,
    gender VARCHAR(20),
    work_email VARCHAR(255) NOT NULL,
    personal_email VARCHAR(255),
    phone VARCHAR(30) NOT NULL,
    alternate_phone VARCHAR(30),
    address_line1 VARCHAR(255),
    address_line2 VARCHAR(255),
    city VARCHAR(100),
    state_code VARCHAR(2),
    pincode VARCHAR(6),
    department_id UUID,
    designation_id UUID,
    joining_date DATE NOT NULL,
    exit_date DATE,
    employment_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    employment_type VARCHAR(20) NOT NULL DEFAULT 'FULL_TIME',
    work_location VARCHAR(150),
    user_id UUID,
    bank_account_enc TEXT,
    bank_account_masked VARCHAR(30),
    bank_ifsc VARCHAR(11),
    bank_account_holder_name VARCHAR(150),
    pan_enc TEXT,
    pan_masked VARCHAR(20),
    version BIGINT NOT NULL DEFAULT 0,
    created_by UUID,
    updated_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_emp_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_emp_org_code UNIQUE (organization_id, employee_code),
    CONSTRAINT fk_emp_dept FOREIGN KEY (organization_id, department_id)
        REFERENCES department(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_emp_desig FOREIGN KEY (organization_id, designation_id)
        REFERENCES designation(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_emp_org_user FOREIGN KEY (organization_id, user_id)
        REFERENCES organization_member(organization_id, user_id) ON DELETE RESTRICT,
    CONSTRAINT chk_emp_status CHECK (employment_status IN ('ACTIVE', 'ON_LEAVE', 'EXITED')),
    CONSTRAINT chk_emp_type CHECK (employment_type IN ('FULL_TIME', 'PART_TIME', 'CONTRACT', 'INTERN')),
    CONSTRAINT chk_emp_exit_date CHECK (exit_date IS NULL OR exit_date >= joining_date),
    CONSTRAINT chk_emp_pincode CHECK (pincode IS NULL OR pincode ~ '^[1-9][0-9]{5}$'),
    CONSTRAINT chk_emp_state CHECK (state_code IS NULL OR state_code ~ '^[0-9]{2}$'),
    CONSTRAINT chk_emp_ifsc CHECK (bank_ifsc IS NULL OR bank_ifsc ~ '^[A-Z]{4}0[A-Z0-9]{6}$')
);

CREATE UNIQUE INDEX uq_emp_org_user_link ON employee(organization_id, user_id) WHERE user_id IS NOT NULL;
CREATE INDEX idx_emp_org_status ON employee(organization_id, employment_status);
CREATE INDEX idx_emp_org_dept ON employee(organization_id, department_id);
CREATE INDEX idx_emp_org_desig ON employee(organization_id, designation_id);
CREATE INDEX idx_emp_org_code ON employee(organization_id, employee_code);
