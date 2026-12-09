-- Stage 11A: Fixed Asset Database & Backend Foundation

CREATE TABLE IF NOT EXISTS fixed_asset_category (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(255) NOT NULL,
    description VARCHAR(500),
    default_method VARCHAR(20) NOT NULL DEFAULT 'SLM',
    default_useful_life_months INTEGER NOT NULL,
    default_residual_percent NUMERIC(7, 4) NOT NULL DEFAULT 5.0000,
    asset_account_id UUID NOT NULL,
    accum_depr_account_id UUID NOT NULL,
    depr_expense_account_id UUID NOT NULL,
    disposal_gain_loss_account_id UUID NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_fac_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_fac_org_code UNIQUE (organization_id, code),
    CONSTRAINT fk_fac_asset_acc_org FOREIGN KEY (organization_id, asset_account_id)
        REFERENCES chart_of_accounts(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_fac_accum_acc_org FOREIGN KEY (organization_id, accum_depr_account_id)
        REFERENCES chart_of_accounts(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_fac_exp_acc_org FOREIGN KEY (organization_id, depr_expense_account_id)
        REFERENCES chart_of_accounts(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_fac_disp_acc_org FOREIGN KEY (organization_id, disposal_gain_loss_account_id)
        REFERENCES chart_of_accounts(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_fac_method CHECK (default_method IN ('SLM', 'WDV')),
    CONSTRAINT chk_fac_life CHECK (default_useful_life_months > 0),
    CONSTRAINT chk_fac_residual_pct CHECK (default_residual_percent >= 0 AND default_residual_percent <= 100)
);

CREATE INDEX IF NOT EXISTS idx_fac_org_active
    ON fixed_asset_category (organization_id, is_active);

CREATE TABLE IF NOT EXISTS fixed_asset (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    category_id UUID NOT NULL,
    asset_code VARCHAR(60) NOT NULL,
    name VARCHAR(255) NOT NULL,
    description VARCHAR(500),
    serial_number VARCHAR(120),
    supplier_id UUID,
    acquisition_date DATE NOT NULL,
    capitalization_date DATE,
    cost NUMERIC(19, 4) NOT NULL,
    residual_value NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    useful_life_months INTEGER NOT NULL,
    depreciation_method VARCHAR(20) NOT NULL,
    wdv_annual_rate NUMERIC(7, 4),
    accumulated_depreciation NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    capitalization_journal_entry_id UUID,
    created_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_fa_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_fa_org_code UNIQUE (organization_id, asset_code),
    CONSTRAINT fk_fa_category_org FOREIGN KEY (organization_id, category_id)
        REFERENCES fixed_asset_category(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_fa_supplier_org FOREIGN KEY (organization_id, supplier_id)
        REFERENCES supplier(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_fa_cap_je_org FOREIGN KEY (organization_id, capitalization_journal_entry_id)
        REFERENCES journal_entry(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_fa_method CHECK (depreciation_method IN ('SLM', 'WDV')),
    CONSTRAINT chk_fa_status CHECK (status IN ('DRAFT', 'ACTIVE', 'FULLY_DEPRECIATED', 'DISPOSED', 'WRITTEN_OFF')),
    CONSTRAINT chk_fa_amounts CHECK (
        cost > 0
        AND residual_value >= 0
        AND residual_value <= cost
        AND useful_life_months > 0
        AND accumulated_depreciation >= 0
        AND accumulated_depreciation <= cost - residual_value
    ),
    CONSTRAINT chk_fa_wdv_rate CHECK (wdv_annual_rate IS NULL OR (wdv_annual_rate > 0 AND wdv_annual_rate <= 100))
);

CREATE INDEX IF NOT EXISTS idx_fa_org_status
    ON fixed_asset (organization_id, status);

CREATE INDEX IF NOT EXISTS idx_fa_org_category
    ON fixed_asset (organization_id, category_id);
