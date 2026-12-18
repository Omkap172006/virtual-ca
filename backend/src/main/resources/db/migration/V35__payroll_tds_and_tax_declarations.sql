-- Stage 13F: Indian Payroll TDS, Section 192 & Tax Declarations

CREATE TABLE payroll_tax_config (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id         UUID NOT NULL REFERENCES organization(id),
    financial_year          VARCHAR(20) NOT NULL,
    assessment_year         VARCHAR(20),
    regime                  VARCHAR(20) NOT NULL CHECK (regime IN ('OLD_REGIME', 'NEW_REGIME')),
    config_version          INT NOT NULL DEFAULT 1 CHECK (config_version >= 1),
    effective_start_date    DATE NOT NULL,
    effective_end_date      DATE NOT NULL,
    status                  VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'ACTIVE', 'ARCHIVED')),
    standard_deduction      NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (standard_deduction >= 0),
    rebate_enabled          BOOLEAN NOT NULL DEFAULT FALSE,
    rebate_income_limit     NUMERIC(19, 4) CHECK (rebate_income_limit IS NULL OR rebate_income_limit >= 0),
    rebate_max_amount       NUMERIC(19, 4) CHECK (rebate_max_amount IS NULL OR rebate_max_amount >= 0),
    surcharge_enabled       BOOLEAN NOT NULL DEFAULT FALSE,
    marginal_relief_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    cess_rate_percent       NUMERIC(7, 4) NOT NULL DEFAULT 0 CHECK (cess_rate_percent >= 0 AND cess_rate_percent <= 100),
    rounding_mode           VARCHAR(20) NOT NULL DEFAULT 'HALF_UP',
    rounding_scale          INT NOT NULL DEFAULT 0 CHECK (rounding_scale >= 0 AND rounding_scale <= 4),
    is_sample_config        BOOLEAN NOT NULL DEFAULT FALSE,
    unsupported_rule_flag   BOOLEAN NOT NULL DEFAULT FALSE,
    unsupported_rule_note   VARCHAR(500),
    created_by              UUID,
    approved_by             UUID,
    approved_at             TIMESTAMPTZ,
    archived_at             TIMESTAMPTZ,
    version                 BIGINT NOT NULL DEFAULT 0,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_tax_cfg_dates CHECK (effective_end_date >= effective_start_date),
    CONSTRAINT uq_tax_cfg_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_tax_cfg_version UNIQUE (organization_id, financial_year, regime, config_version)
);

CREATE UNIQUE INDEX uq_tax_cfg_active
    ON payroll_tax_config (organization_id, financial_year, regime)
    WHERE status = 'ACTIVE';

CREATE INDEX idx_tax_cfg_org_fy ON payroll_tax_config (organization_id, financial_year, regime, status);

CREATE TABLE payroll_tax_slab (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id   UUID NOT NULL REFERENCES organization(id),
    tax_config_id     UUID NOT NULL,
    lower_bound       NUMERIC(19, 4) NOT NULL CHECK (lower_bound >= 0),
    upper_bound       NUMERIC(19, 4),
    tax_rate_percent  NUMERIC(7, 4) NOT NULL CHECK (tax_rate_percent >= 0 AND tax_rate_percent <= 100),
    display_order     INT NOT NULL DEFAULT 1,
    CONSTRAINT chk_tax_slab_bounds CHECK (upper_bound IS NULL OR upper_bound > lower_bound),
    CONSTRAINT fk_tax_slab_cfg FOREIGN KEY (organization_id, tax_config_id)
        REFERENCES payroll_tax_config (organization_id, id) ON DELETE CASCADE
);

CREATE INDEX idx_tax_slab_cfg ON payroll_tax_slab (organization_id, tax_config_id, display_order);

CREATE TABLE payroll_tax_rule (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id   UUID NOT NULL REFERENCES organization(id),
    tax_config_id     UUID NOT NULL,
    rule_type         VARCHAR(30) NOT NULL CHECK (rule_type IN ('SURCHARGE_SLAB', 'DEDUCTION_LIMIT', 'EXEMPTION_LIMIT')),
    category_code     VARCHAR(50) NOT NULL,
    category_name     VARCHAR(150),
    threshold_from    NUMERIC(19, 4) CHECK (threshold_from IS NULL OR threshold_from >= 0),
    threshold_to      NUMERIC(19, 4),
    rate_percent      NUMERIC(7, 4) CHECK (rate_percent IS NULL OR (rate_percent >= 0 AND rate_percent <= 100)),
    max_limit_amount  NUMERIC(19, 4) CHECK (max_limit_amount IS NULL OR max_limit_amount >= 0),
    requires_approval BOOLEAN NOT NULL DEFAULT TRUE,
    display_order     INT NOT NULL DEFAULT 1,
    CONSTRAINT fk_tax_rule_cfg FOREIGN KEY (organization_id, tax_config_id)
        REFERENCES payroll_tax_config (organization_id, id) ON DELETE CASCADE
);

CREATE INDEX idx_tax_rule_cfg ON payroll_tax_rule (organization_id, tax_config_id, rule_type);

CREATE TABLE employee_tax_regime_selection (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id),
    employee_id     UUID NOT NULL,
    financial_year  VARCHAR(20) NOT NULL,
    regime          VARCHAR(20) NOT NULL CHECK (regime IN ('OLD_REGIME', 'NEW_REGIME')),
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'SUPERSEDED')),
    submitted_by    UUID,
    selected_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    notes           VARCHAR(500),
    version         BIGINT NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_emp_regime_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_emp_regime_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee (organization_id, id) ON DELETE RESTRICT
);

CREATE UNIQUE INDEX uq_emp_regime_active
    ON employee_tax_regime_selection (organization_id, employee_id, financial_year)
    WHERE status = 'ACTIVE';

CREATE INDEX idx_emp_regime_lookup ON employee_tax_regime_selection (organization_id, employee_id, financial_year);

CREATE TABLE employee_tax_declaration (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id       UUID NOT NULL REFERENCES organization(id),
    employee_id           UUID NOT NULL,
    financial_year        VARCHAR(20) NOT NULL,
    category_code         VARCHAR(50) NOT NULL,
    category_type         VARCHAR(30) NOT NULL CHECK (category_type IN ('DEDUCTION', 'EXEMPTION', 'PREVIOUS_EMPLOYER', 'OTHER_INCOME')),
    declared_amount       NUMERIC(19, 4) NOT NULL CHECK (declared_amount >= 0),
    approved_amount       NUMERIC(19, 4) CHECK (approved_amount IS NULL OR approved_amount >= 0),
    previous_employer_tds NUMERIC(19, 4) CHECK (previous_employer_tds IS NULL OR previous_employer_tds >= 0),
    description           VARCHAR(500),
    status                VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'SUBMITTED', 'APPROVED', 'REJECTED')),
    submitted_at          TIMESTAMPTZ,
    reviewed_by           UUID,
    reviewed_at           TIMESTAMPTZ,
    rejection_reason      VARCHAR(500),
    created_by            UUID,
    version               BIGINT NOT NULL DEFAULT 0,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_emp_decl_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_emp_decl_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_emp_decl_lookup ON employee_tax_declaration (organization_id, employee_id, financial_year, status);

CREATE TABLE payroll_tds_calculation (
    id                        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id           UUID NOT NULL REFERENCES organization(id),
    employee_id               UUID NOT NULL,
    financial_year            VARCHAR(20) NOT NULL,
    payroll_period_id         UUID,
    payroll_run_id            UUID,
    regime                    VARCHAR(20) NOT NULL CHECK (regime IN ('OLD_REGIME', 'NEW_REGIME')),
    tax_config_id             UUID NOT NULL,
    config_version            INT NOT NULL,
    projected_annual_gross    NUMERIC(19, 4) NOT NULL DEFAULT 0,
    projected_taxable_salary  NUMERIC(19, 4) NOT NULL DEFAULT 0,
    eligible_deductions       NUMERIC(19, 4) NOT NULL DEFAULT 0,
    exemptions                NUMERIC(19, 4) NOT NULL DEFAULT 0,
    taxable_income            NUMERIC(19, 4) NOT NULL DEFAULT 0,
    tax_before_rebate         NUMERIC(19, 4) NOT NULL DEFAULT 0,
    rebate_amount             NUMERIC(19, 4) NOT NULL DEFAULT 0,
    surcharge_amount          NUMERIC(19, 4) NOT NULL DEFAULT 0,
    marginal_relief_amount    NUMERIC(19, 4) NOT NULL DEFAULT 0,
    cess_amount               NUMERIC(19, 4) NOT NULL DEFAULT 0,
    annual_estimated_tax      NUMERIC(19, 4) NOT NULL DEFAULT 0,
    tds_already_deducted      NUMERIC(19, 4) NOT NULL DEFAULT 0,
    remaining_estimated_tax   NUMERIC(19, 4) NOT NULL DEFAULT 0,
    remaining_periods         INT NOT NULL DEFAULT 1 CHECK (remaining_periods >= 1),
    suggested_monthly_tds     NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (suggested_monthly_tds >= 0),
    calculation_status        VARCHAR(20) NOT NULL CHECK (calculation_status IN ('CALCULATED', 'FAILED')),
    error_message             VARCHAR(1000),
    input_snapshot_json       TEXT NOT NULL,
    output_snapshot_json      TEXT NOT NULL,
    recalculation_of_id       UUID,
    calculated_by             UUID,
    calculated_at             TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_tds_calc_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_tds_calc_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_tds_calc_cfg FOREIGN KEY (organization_id, tax_config_id)
        REFERENCES payroll_tax_config (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_tds_calc_period FOREIGN KEY (organization_id, payroll_period_id)
        REFERENCES payroll_period (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_tds_calc_run FOREIGN KEY (organization_id, payroll_run_id)
        REFERENCES payroll_run (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_tds_calc_emp_fy ON payroll_tds_calculation (organization_id, employee_id, financial_year, calculated_at DESC);
CREATE INDEX idx_tds_calc_run ON payroll_tds_calculation (organization_id, payroll_run_id);
