-- Stage 11C: Fixed Asset Acquisition & Capitalization

ALTER TABLE fixed_asset
    ADD COLUMN IF NOT EXISTS capitalization_source VARCHAR(30),
    ADD COLUMN IF NOT EXISTS capitalization_voucher_id UUID,
    ADD COLUMN IF NOT EXISTS capitalization_funding_account_id UUID,
    ADD COLUMN IF NOT EXISTS capitalization_amount NUMERIC(19, 4),
    ADD COLUMN IF NOT EXISTS capitalization_idempotency_key VARCHAR(120),
    ADD COLUMN IF NOT EXISTS capitalized_by UUID,
    ADD COLUMN IF NOT EXISTS capitalized_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE fixed_asset
    ADD CONSTRAINT fk_fa_cap_voucher_org
        FOREIGN KEY (organization_id, capitalization_voucher_id)
        REFERENCES accounting_voucher(organization_id, id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_fa_cap_funding_acc_org
        FOREIGN KEY (organization_id, capitalization_funding_account_id)
        REFERENCES chart_of_accounts(organization_id, id) ON DELETE RESTRICT,
    ADD CONSTRAINT chk_fa_cap_source
        CHECK (capitalization_source IS NULL OR capitalization_source IN ('EXISTING_TRANSACTION', 'DIRECT_ACQUISITION')),
    ADD CONSTRAINT chk_fa_cap_amount
        CHECK (capitalization_amount IS NULL OR capitalization_amount > 0);

CREATE UNIQUE INDEX IF NOT EXISTS uq_fa_org_cap_je
    ON fixed_asset (organization_id, capitalization_journal_entry_id)
    WHERE capitalization_journal_entry_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_fa_org_cap_voucher
    ON fixed_asset (organization_id, capitalization_voucher_id)
    WHERE capitalization_voucher_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_fa_org_cap_idem
    ON fixed_asset (organization_id, capitalization_idempotency_key)
    WHERE capitalization_idempotency_key IS NOT NULL;
