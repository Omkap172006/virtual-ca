-- Stage 11F: Fixed Asset Disposal, Sale & Write-off

CREATE TABLE IF NOT EXISTS fixed_asset_disposal (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    asset_id UUID NOT NULL,
    disposal_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'POSTED',
    prior_asset_status VARCHAR(30) NOT NULL,
    disposal_date DATE NOT NULL,
    accounting_period_id UUID REFERENCES accounting_period(id) ON DELETE RESTRICT,
    asset_cost NUMERIC(19, 4) NOT NULL,
    accumulated_depreciation NUMERIC(19, 4) NOT NULL,
    net_book_value NUMERIC(19, 4) NOT NULL,
    proceeds_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    gain_loss_amount NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    proceeds_account_id UUID,
    gain_loss_account_id UUID NOT NULL,
    journal_entry_id UUID NOT NULL,
    reversal_journal_entry_id UUID,
    reason VARCHAR(500) NOT NULL,
    notes VARCHAR(1000),
    idempotency_key VARCHAR(120),
    created_by UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    reversed_by UUID,
    reversed_at TIMESTAMP WITH TIME ZONE,
    reversal_reason VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_fad_org_id UNIQUE (organization_id, id),
    CONSTRAINT fk_fad_asset_org FOREIGN KEY (organization_id, asset_id)
        REFERENCES fixed_asset(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_fad_proceeds_acc_org FOREIGN KEY (organization_id, proceeds_account_id)
        REFERENCES chart_of_accounts(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_fad_gain_loss_acc_org FOREIGN KEY (organization_id, gain_loss_account_id)
        REFERENCES chart_of_accounts(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_fad_je_org FOREIGN KEY (organization_id, journal_entry_id)
        REFERENCES journal_entry(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_fad_rev_je_org FOREIGN KEY (organization_id, reversal_journal_entry_id)
        REFERENCES journal_entry(organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT chk_fad_type CHECK (disposal_type IN ('SALE', 'WRITE_OFF')),
    CONSTRAINT chk_fad_status CHECK (status IN ('POSTED', 'REVERSED')),
    CONSTRAINT chk_fad_prior_status CHECK (prior_asset_status IN ('ACTIVE', 'FULLY_DEPRECIATED')),
    CONSTRAINT chk_fad_amounts CHECK (
        asset_cost > 0
        AND accumulated_depreciation >= 0
        AND net_book_value >= 0
        AND proceeds_amount >= 0
    )
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_fad_active_asset
    ON fixed_asset_disposal (organization_id, asset_id)
    WHERE status = 'POSTED';

CREATE UNIQUE INDEX IF NOT EXISTS uq_fad_org_idem
    ON fixed_asset_disposal (organization_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_fad_org_date
    ON fixed_asset_disposal (organization_id, disposal_date DESC);
