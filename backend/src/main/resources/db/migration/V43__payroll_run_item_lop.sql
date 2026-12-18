-- Stage 15F.1: Persist attendance-derived LOP directly on payroll_run_item
-- V1-V42 remain immutable.

ALTER TABLE payroll_run_item
    ADD COLUMN gross_before_lop NUMERIC(19, 4) NOT NULL DEFAULT 0,
    ADD COLUMN lop_days         NUMERIC(7, 2)  NOT NULL DEFAULT 0 CHECK (lop_days >= 0),
    ADD COLUMN lop_amount       NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (lop_amount >= 0);

-- Backfill gross_before_lop for historical rows where LOP was not applied
UPDATE payroll_run_item
SET gross_before_lop = total_earnings
WHERE gross_before_lop = 0 AND total_earnings > 0;
