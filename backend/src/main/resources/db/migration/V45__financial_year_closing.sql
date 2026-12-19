-- Stage 16D: Financial Year-End Closing & Retained Earnings Transfer
-- V1-V44 remain immutable.

ALTER TABLE financial_year
    ADD COLUMN closed_at TIMESTAMPTZ,
    ADD COLUMN closed_by UUID,
    ADD COLUMN retained_earnings_account_id UUID REFERENCES chart_of_accounts(id) ON DELETE RESTRICT,
    ADD COLUMN closing_journal_entry_id UUID REFERENCES journal_entry(id) ON DELETE RESTRICT;

CREATE UNIQUE INDEX uq_fy_closing_journal_id
    ON financial_year (closing_journal_entry_id)
    WHERE closing_journal_entry_id IS NOT NULL;

CREATE TABLE financial_year_closing (
    id                           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id              UUID NOT NULL REFERENCES organization(id) ON DELETE RESTRICT,
    financial_year_id            UUID NOT NULL,
    retained_earnings_account_id UUID NOT NULL REFERENCES chart_of_accounts(id) ON DELETE RESTRICT,
    closing_journal_entry_id     UUID REFERENCES journal_entry(id) ON DELETE RESTRICT,
    total_income                 NUMERIC(19, 4) NOT NULL DEFAULT 0,
    total_expense                NUMERIC(19, 4) NOT NULL DEFAULT 0,
    net_profit_or_loss           NUMERIC(19, 4) NOT NULL DEFAULT 0,
    closing_entry_posted         BOOLEAN NOT NULL DEFAULT FALSE,
    closed_by                    UUID NOT NULL,
    closed_at                    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    notes                        VARCHAR(1000),
    created_at                   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_fy_closing_org_fy UNIQUE (organization_id, financial_year_id),
    CONSTRAINT uq_fy_closing_journal UNIQUE (closing_journal_entry_id),
    CONSTRAINT fk_fy_closing_fy FOREIGN KEY (organization_id, financial_year_id)
        REFERENCES financial_year (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_fy_closing_org ON financial_year_closing (organization_id, closed_at DESC);
