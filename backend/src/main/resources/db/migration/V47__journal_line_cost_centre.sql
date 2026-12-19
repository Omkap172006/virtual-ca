-- Stage 17C: Journal-Line & Voucher-Line Cost Centre Assignment & Posting Integration
-- V1-V46 remain immutable.

-- Enforce case-insensitive cost-centre code uniqueness per organization at DB level
CREATE UNIQUE INDEX uq_cost_centre_org_lower_code
    ON cost_centre (organization_id, LOWER(code));

-- Nullable line-level cost centre dimension on journal_entry_line (historical rows remain NULL)
ALTER TABLE journal_entry_line
    ADD COLUMN cost_centre_id UUID REFERENCES cost_centre(id) ON DELETE RESTRICT;

CREATE INDEX idx_jel_cost_centre
    ON journal_entry_line (cost_centre_id, account_id)
    WHERE cost_centre_id IS NOT NULL;

-- Nullable line-level cost centre dimension on accounting_voucher_line (historical rows remain NULL)
ALTER TABLE accounting_voucher_line
    ADD COLUMN cost_centre_id UUID REFERENCES cost_centre(id) ON DELETE RESTRICT;

CREATE INDEX idx_avl_cost_centre
    ON accounting_voucher_line (cost_centre_id, account_id)
    WHERE cost_centre_id IS NOT NULL;
