-- Stage 13E: Payroll Accounting Integration & Disbursements

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_je_org_id') THEN
        ALTER TABLE journal_entry ADD CONSTRAINT uq_je_org_id UNIQUE (organization_id, id);
    END IF;
END $$;

CREATE TABLE payroll_accounting_record (
    id                                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id                      UUID NOT NULL REFERENCES organization(id),
    payroll_run_id                       UUID NOT NULL,
    journal_entry_id                     UUID NOT NULL,
    accounting_period_id                 UUID,
    posting_date                         DATE NOT NULL,
    posting_status                       VARCHAR(20) NOT NULL CHECK (posting_status IN ('POSTED', 'REVERSED')),
    net_salary_payable_account_id        UUID NOT NULL,
    employer_contrib_expense_account_id  UUID,
    employer_contrib_payable_account_id  UUID,
    total_salary_expense                 NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (total_salary_expense >= 0),
    total_employer_contrib_expense       NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (total_employer_contrib_expense >= 0),
    total_net_salary_payable             NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (total_net_salary_payable >= 0),
    total_employee_deduction_liability   NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (total_employee_deduction_liability >= 0),
    total_employer_contrib_payable       NUMERIC(19, 4) NOT NULL DEFAULT 0 CHECK (total_employer_contrib_payable >= 0),
    total_debit                          NUMERIC(19, 4) NOT NULL CHECK (total_debit > 0),
    total_credit                         NUMERIC(19, 4) NOT NULL CHECK (total_credit > 0),
    posted_by                            UUID,
    posted_at                            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    reversal_journal_entry_id            UUID,
    reversed_by                          UUID,
    reversed_at                          TIMESTAMPTZ,
    reversal_reason                      VARCHAR(500),
    version                              BIGINT NOT NULL DEFAULT 0,
    created_at                           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at                           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_payroll_acc_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_payroll_acc_run UNIQUE (organization_id, payroll_run_id),
    CONSTRAINT uq_payroll_acc_je UNIQUE (organization_id, journal_entry_id),
    CONSTRAINT fk_payroll_acc_run FOREIGN KEY (organization_id, payroll_run_id)
        REFERENCES payroll_run (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_payroll_acc_je FOREIGN KEY (organization_id, journal_entry_id)
        REFERENCES journal_entry (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_payroll_acc_rev_je FOREIGN KEY (organization_id, reversal_journal_entry_id)
        REFERENCES journal_entry (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_payroll_acc_net_acct FOREIGN KEY (organization_id, net_salary_payable_account_id)
        REFERENCES chart_of_accounts (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_payroll_acc_emp_exp_acct FOREIGN KEY (organization_id, employer_contrib_expense_account_id)
        REFERENCES chart_of_accounts (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_payroll_acc_emp_pay_acct FOREIGN KEY (organization_id, employer_contrib_payable_account_id)
        REFERENCES chart_of_accounts (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_payroll_acc_org_status ON payroll_accounting_record (organization_id, posting_status);
CREATE INDEX idx_payroll_acc_je ON payroll_accounting_record (organization_id, journal_entry_id);

CREATE TABLE payroll_payment_allocation (
    id                            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id               UUID NOT NULL REFERENCES organization(id),
    payroll_run_id                UUID NOT NULL,
    payroll_run_item_id           UUID NOT NULL,
    employee_id                   UUID NOT NULL,
    payroll_accounting_record_id  UUID NOT NULL,
    payment_voucher_id            UUID NOT NULL,
    payment_account_id            UUID NOT NULL,
    payment_amount                NUMERIC(19, 4) NOT NULL CHECK (payment_amount > 0),
    payment_date                  DATE NOT NULL,
    payment_reference             VARCHAR(120),
    status                        VARCHAR(20) NOT NULL DEFAULT 'POSTED' CHECK (status IN ('POSTED', 'REVERSED')),
    reversal_voucher_id           UUID,
    reversal_journal_entry_id     UUID,
    reversed_by                   UUID,
    reversed_at                   TIMESTAMPTZ,
    reversal_reason               VARCHAR(500),
    created_by                    UUID,
    created_at                    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at                    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version                       BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_payroll_alloc_org_id UNIQUE (organization_id, id),
    CONSTRAINT uq_payroll_alloc_voucher UNIQUE (organization_id, payment_voucher_id),
    CONSTRAINT fk_payroll_alloc_run FOREIGN KEY (organization_id, payroll_run_id)
        REFERENCES payroll_run (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_payroll_alloc_item FOREIGN KEY (organization_id, payroll_run_item_id)
        REFERENCES payroll_run_item (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_payroll_alloc_emp FOREIGN KEY (organization_id, employee_id)
        REFERENCES employee (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_payroll_alloc_acc FOREIGN KEY (organization_id, payroll_accounting_record_id)
        REFERENCES payroll_accounting_record (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_payroll_alloc_voucher FOREIGN KEY (organization_id, payment_voucher_id)
        REFERENCES accounting_voucher (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_payroll_alloc_pay_acct FOREIGN KEY (organization_id, payment_account_id)
        REFERENCES chart_of_accounts (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_payroll_alloc_rev_voucher FOREIGN KEY (organization_id, reversal_voucher_id)
        REFERENCES accounting_voucher (organization_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_payroll_alloc_rev_je FOREIGN KEY (organization_id, reversal_journal_entry_id)
        REFERENCES journal_entry (organization_id, id) ON DELETE RESTRICT
);

CREATE INDEX idx_payroll_alloc_run ON payroll_payment_allocation (organization_id, payroll_run_id, status);
CREATE INDEX idx_payroll_alloc_item ON payroll_payment_allocation (organization_id, payroll_run_item_id, status);
CREATE INDEX idx_payroll_alloc_emp ON payroll_payment_allocation (organization_id, employee_id, payment_date);
CREATE INDEX idx_payroll_alloc_voucher ON payroll_payment_allocation (organization_id, payment_voucher_id);
