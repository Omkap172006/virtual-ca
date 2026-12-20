-- Stage 17D: Enforce DB-level tenant isolation for line-level cost_centre_id references
-- V1-V47 remain immutable. Historical NULL assignments are preserved untouched.

CREATE OR REPLACE FUNCTION trg_enforce_jel_cost_centre_tenant()
RETURNS TRIGGER AS $$
DECLARE
    v_je_org UUID;
    v_cc_org UUID;
BEGIN
    IF NEW.cost_centre_id IS NOT NULL THEN
        SELECT organization_id INTO v_je_org
        FROM journal_entry
        WHERE id = NEW.journal_entry_id;

        SELECT organization_id INTO v_cc_org
        FROM cost_centre
        WHERE id = NEW.cost_centre_id;

        IF v_je_org IS NULL OR v_cc_org IS NULL OR v_je_org <> v_cc_org THEN
            RAISE EXCEPTION 'Cross-tenant violation: cost_centre_id % does not belong to journal_entry organization %',
                NEW.cost_centre_id, v_je_org
                USING ERRCODE = '23503';
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_jel_cost_centre_tenant
    BEFORE INSERT OR UPDATE OF cost_centre_id, journal_entry_id ON journal_entry_line
    FOR EACH ROW
    EXECUTE FUNCTION trg_enforce_jel_cost_centre_tenant();

CREATE OR REPLACE FUNCTION trg_enforce_avl_cost_centre_tenant()
RETURNS TRIGGER AS $$
DECLARE
    v_v_org  UUID;
    v_cc_org UUID;
BEGIN
    IF NEW.cost_centre_id IS NOT NULL THEN
        SELECT organization_id INTO v_v_org
        FROM accounting_voucher
        WHERE id = NEW.voucher_id;

        SELECT organization_id INTO v_cc_org
        FROM cost_centre
        WHERE id = NEW.cost_centre_id;

        IF v_v_org IS NULL OR v_cc_org IS NULL OR v_v_org <> v_cc_org THEN
            RAISE EXCEPTION 'Cross-tenant violation: cost_centre_id % does not belong to accounting_voucher organization %',
                NEW.cost_centre_id, v_v_org
                USING ERRCODE = '23503';
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_avl_cost_centre_tenant
    BEFORE INSERT OR UPDATE OF cost_centre_id, voucher_id ON accounting_voucher_line
    FOR EACH ROW
    EXECUTE FUNCTION trg_enforce_avl_cost_centre_tenant();
