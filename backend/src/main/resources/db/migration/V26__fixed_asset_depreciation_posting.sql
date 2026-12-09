-- Stage 11E: Fixed Asset Depreciation Journal Posting & Reversal

ALTER TABLE fixed_asset_depreciation_schedule
    ADD COLUMN IF NOT EXISTS posting_date DATE,
    ADD COLUMN IF NOT EXISTS posting_idempotency_key VARCHAR(120),
    ADD COLUMN IF NOT EXISTS posted_by UUID,
    ADD COLUMN IF NOT EXISTS posted_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN IF NOT EXISTS reversal_journal_entry_id UUID,
    ADD COLUMN IF NOT EXISTS reversed_by UUID,
    ADD COLUMN IF NOT EXISTS reversed_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN IF NOT EXISTS reversal_reason VARCHAR(500);

ALTER TABLE fixed_asset_depreciation_schedule
    ADD CONSTRAINT fk_fads_rev_je_org
        FOREIGN KEY (organization_id, reversal_journal_entry_id)
        REFERENCES journal_entry(organization_id, id) ON DELETE RESTRICT;

CREATE UNIQUE INDEX IF NOT EXISTS uq_fads_org_post_idem
    ON fixed_asset_depreciation_schedule (organization_id, posting_idempotency_key)
    WHERE posting_idempotency_key IS NOT NULL;
