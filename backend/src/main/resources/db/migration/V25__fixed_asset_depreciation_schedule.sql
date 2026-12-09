-- Stage 11D: Fixed Asset Depreciation Schedule Engine

CREATE TABLE IF NOT EXISTS fixed_asset_depreciation_schedule (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    asset_id UUID NOT NULL,
    schedule_version INTEGER NOT NULL,
    period_number INTEGER NOT NULL,
    period_year INTEGER NOT NULL,
    period_month INTEGER NOT NULL,
    period_start_date DATE NOT NULL,
    period_end_date DATE NOT NULL,
    opening_nbv NUMERIC(19, 4) NOT NULL,
    depreciation_amount NUMERIC(19, 4) NOT NULL,
    closing_accumulated_depreciation NUMERIC(19, 4) NOT NULL,
    closing_nbv NUMERIC(19, 4) NOT NULL,
    calculation_method VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PLANNED',
    journal_entry_id UUID,
    created_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_fads_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_fads_asset_org FOREIGN KEY (organization_id, asset_id)
        REFERENCES fixed_asset(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_fads_je_org FOREIGN KEY (organization_id, journal_entry_id)
        REFERENCES journal_entry(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT uq_fads_asset_ver_period UNIQUE (organization_id, asset_id, schedule_version, period_number),
    CONSTRAINT chk_fads_ver_period CHECK (schedule_version >= 1 AND period_number >= 1),
    CONSTRAINT chk_fads_year_month CHECK (period_year >= 1900 AND period_month BETWEEN 1 AND 12),
    CONSTRAINT chk_fads_dates CHECK (period_end_date >= period_start_date),
    CONSTRAINT chk_fads_amounts CHECK (
        opening_nbv >= 0
        AND depreciation_amount >= 0
        AND closing_accumulated_depreciation >= 0
        AND closing_nbv >= 0
    ),
    CONSTRAINT chk_fads_method CHECK (calculation_method IN ('SLM', 'WDV')),
    CONSTRAINT chk_fads_status CHECK (status IN ('PLANNED', 'POSTED', 'REVERSED', 'SUPERSEDED'))
);

-- Prevent overlapping active (PLANNED or POSTED) canonical monthly periods for the same asset
CREATE UNIQUE INDEX IF NOT EXISTS uq_fads_active_asset_month
    ON fixed_asset_depreciation_schedule (organization_id, asset_id, period_year, period_month)
    WHERE status IN ('PLANNED', 'POSTED');

CREATE INDEX IF NOT EXISTS idx_fads_org_asset_ver
    ON fixed_asset_depreciation_schedule (organization_id, asset_id, schedule_version, period_number);

CREATE INDEX IF NOT EXISTS idx_fads_org_status
    ON fixed_asset_depreciation_schedule (organization_id, status);
