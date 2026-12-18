-- Stage 14B: Expense Categories, Claims & Employee Self-Service Submission

CREATE TABLE expense_category (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id),
    code            VARCHAR(50) NOT NULL,
    name            VARCHAR(150) NOT NULL,
    description     VARCHAR(500),
    gl_account_id   UUID NOT NULL,
    per_claim_limit NUMERIC(19, 4) CHECK (per_claim_limit IS NULL OR per_claim_limit >= 0),
    monthly_limit   NUMERIC(19, 4) CHECK (monthly_limit IS NULL OR monthly_limit >= 0),
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_by      UUID,
    version         BIGINT NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_exp_cat_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_exp_cat_org_code UNIQUE (organization_id, code),
    CONSTRAINT fk_exp_cat_gl FOREIGN KEY (organization_id, gl_account_id)
        REFERENCES chart_of_accounts (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_exp_cat_org_active ON expense_category (organization_id, active);

CREATE TABLE expense_claim (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id      UUID NOT NULL REFERENCES organization(id),
    employee_id          UUID NOT NULL,
    claim_number         VARCHAR(50) NOT NULL,
    claim_date           DATE NOT NULL,
    accounting_period_id UUID,
    description          VARCHAR(500),
    total_amount         NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (total_amount >= 0),
    status               VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'SUBMITTED')),
    submitted_at         TIMESTAMPTZ,
    created_by           UUID,
    version              BIGINT NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_exp_claim_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_exp_claim_number UNIQUE (organization_id, claim_number),
    CONSTRAINT fk_exp_claim_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_exp_claim_org_status ON expense_claim (organization_id, status, claim_date DESC);
CREATE INDEX idx_exp_claim_emp ON expense_claim (organization_id, employee_id, claim_date DESC);

CREATE TABLE expense_claim_line (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id     UUID NOT NULL REFERENCES organization(id),
    expense_claim_id    UUID NOT NULL,
    expense_category_id UUID NOT NULL,
    gl_account_id       UUID NOT NULL,
    expense_date        DATE NOT NULL,
    merchant_name       VARCHAR(150),
    description         VARCHAR(500),
    amount              NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    vendor_gstin        VARCHAR(15),
    gst_amount          NUMERIC(19, 4) CHECK (gst_amount IS NULL OR gst_amount >= 0),
    invoice_reference   VARCHAR(100),
    display_order       INT NOT NULL DEFAULT 1,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_exp_line_claim FOREIGN KEY (organization_id, expense_claim_id)
        REFERENCES expense_claim (organization_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_exp_line_cat FOREIGN KEY (organization_id, expense_category_id)
        REFERENCES expense_category (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_exp_line_gl FOREIGN KEY (organization_id, gl_account_id)
        REFERENCES chart_of_accounts (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_exp_line_claim ON expense_claim_line (organization_id, expense_claim_id, display_order);
CREATE INDEX idx_exp_line_cat_date ON expense_claim_line (organization_id, expense_category_id, expense_date);
