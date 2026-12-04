-- Stage 4 Phase B: Journal Entry Concurrency and Financial Year Linkage Migration

-- 1. Add financial_year_id column to journal_entry table
ALTER TABLE journal_entry
    ADD COLUMN IF NOT EXISTS financial_year_id UUID REFERENCES financial_year(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_je_fy ON journal_entry(organization_id, financial_year_id);

-- 2. Concurrency-safe atomic sequence table for organization journal numbering
CREATE TABLE IF NOT EXISTS journal_sequence (
    organization_id UUID NOT NULL REFERENCES organization(id) ON DELETE CASCADE,
    fiscal_year INT NOT NULL,
    last_sequence_number BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (organization_id, fiscal_year)
);

CREATE INDEX IF NOT EXISTS idx_journal_sequence_org_year ON journal_sequence(organization_id, fiscal_year);

-- 3. Backfill financial_year_id from financial_period_id where possible
UPDATE journal_entry je
SET financial_year_id = ap.financial_year_id
FROM accounting_period ap
WHERE je.financial_period_id = ap.id
  AND je.financial_year_id IS NULL;

-- 4. Also backfill financial_year_id by entry_date matching financial_year ranges where still null
UPDATE journal_entry je
SET financial_year_id = fy.id
FROM financial_year fy
WHERE je.organization_id = fy.organization_id
  AND je.entry_date BETWEEN fy.start_date AND fy.end_date
  AND je.financial_year_id IS NULL;

