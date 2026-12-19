package com.virtualca.service.accounting;

import com.virtualca.model.accounting.*;
import com.virtualca.model.gst.GstDocumentStatus;
import com.virtualca.model.hr.ExpenseAccountingStatus;
import com.virtualca.model.hr.ExpenseClaimStatus;
import com.virtualca.model.hr.PayrollRunStatus;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Modular, read-only period-close readiness checks using aggregate JPQL COUNT queries.
 * Zero financial side effects, zero N+1 queries, zero sensitive payroll/banking exposure.
 */
@Component
public class PeriodCloseChecks {

    private final EntityManager em;

    public PeriodCloseChecks(EntityManager em) {
        this.em = em;
    }

    public List<PeriodCloseCheck> allChecks() {
        return List.of(
                this::checkDraftVouchers,
                this::checkDraftJournalEntries,
                this::checkDraftBankReconciliations,
                this::checkDraftGstDocuments,
                this::checkPlannedDepreciation,
                this::checkUnfinalizedPayrollRuns,
                this::checkPendingExpenseApprovals,
                this::checkApprovedUnaccruedExpenses,
                this::checkInventoryInfo
        );
    }

    private PeriodCloseCheck.CheckResult checkDraftVouchers(UUID orgId, AccountingPeriod p) {
        long count = em.createQuery(
                        "SELECT COUNT(v) FROM AccountingVoucher v WHERE v.organizationId = :orgId "
                                + "AND v.voucherDate BETWEEN :start AND :end AND v.status = 'DRAFT'", Long.class)
                .setParameter("orgId", orgId)
                .setParameter("start", p.getStartDate())
                .setParameter("end", p.getEndDate())
                .getSingleResult();
        return new PeriodCloseCheck.CheckResult(
                "ACC_DRAFT_VOUCHERS",
                "Unposted Draft Vouchers",
                "All accounting vouchers dated within the period must be posted or cancelled before close.",
                "ACCOUNTING",
                PeriodCloseSeverity.BLOCKER,
                count == 0 ? PeriodCloseItemStatus.PASS : PeriodCloseItemStatus.FAIL,
                (int) count,
                count == 0 ? "No draft vouchers found." : count + " draft voucher(s) remain unposted in this period."
        );
    }

    private PeriodCloseCheck.CheckResult checkDraftJournalEntries(UUID orgId, AccountingPeriod p) {
        long count = em.createQuery(
                        "SELECT COUNT(j) FROM JournalEntry j WHERE j.organizationId = :orgId "
                                + "AND j.entryDate BETWEEN :start AND :end AND j.status = :status", Long.class)
                .setParameter("orgId", orgId)
                .setParameter("start", p.getStartDate())
                .setParameter("end", p.getEndDate())
                .setParameter("status", JournalEntryStatus.DRAFT)
                .getSingleResult();
        return new PeriodCloseCheck.CheckResult(
                "ACC_DRAFT_JOURNAL_ENTRIES",
                "Unposted Draft Journal Entries",
                "Manual or system journal entries in the period must be posted before close.",
                "ACCOUNTING",
                PeriodCloseSeverity.BLOCKER,
                count == 0 ? PeriodCloseItemStatus.PASS : PeriodCloseItemStatus.FAIL,
                (int) count,
                count == 0 ? "No draft journal entries found." : count + " draft journal entry(ies) remain unposted."
        );
    }

    private PeriodCloseCheck.CheckResult checkDraftBankReconciliations(UUID orgId, AccountingPeriod p) {
        long count = em.createQuery(
                        "SELECT COUNT(b) FROM BankReconciliation b WHERE b.organizationId = :orgId "
                                + "AND b.asOfDate BETWEEN :start AND :end AND b.status = :status", Long.class)
                .setParameter("orgId", orgId)
                .setParameter("start", p.getStartDate())
                .setParameter("end", p.getEndDate())
                .setParameter("status", BankReconciliationStatus.DRAFT)
                .getSingleResult();
        return new PeriodCloseCheck.CheckResult(
                "BANK_DRAFT_RECONCILIATIONS",
                "Incomplete Bank Reconciliations",
                "Review and finalize draft Bank Reconciliation Statements (BRS) for the period.",
                "BANKING",
                PeriodCloseSeverity.WARNING,
                count == 0 ? PeriodCloseItemStatus.PASS : PeriodCloseItemStatus.WARNING,
                (int) count,
                count == 0 ? "No incomplete draft bank reconciliations." : count + " draft BRS record(s) pending finalization."
        );
    }

    private PeriodCloseCheck.CheckResult checkDraftGstDocuments(UUID orgId, AccountingPeriod p) {
        long count = em.createQuery(
                        "SELECT COUNT(g) FROM GstDocument g WHERE g.organizationId = :orgId "
                                + "AND g.documentDate BETWEEN :start AND :end AND g.status = :status", Long.class)
                .setParameter("orgId", orgId)
                .setParameter("start", p.getStartDate())
                .setParameter("end", p.getEndDate())
                .setParameter("status", GstDocumentStatus.DRAFT)
                .getSingleResult();
        return new PeriodCloseCheck.CheckResult(
                "GST_DRAFT_DOCUMENTS",
                "Draft GST Documents",
                "Review draft sales/purchase GST documents. Note: live GSTN/IRP filing is MOCK-only and not verified here.",
                "GST",
                PeriodCloseSeverity.WARNING,
                count == 0 ? PeriodCloseItemStatus.PASS : PeriodCloseItemStatus.WARNING,
                (int) count,
                count == 0 ? "No draft GST documents found (live GSTN filing not verified)." : count + " draft GST document(s) remain unposted."
        );
    }

    private PeriodCloseCheck.CheckResult checkPlannedDepreciation(UUID orgId, AccountingPeriod p) {
        long count = em.createQuery(
                        "SELECT COUNT(d) FROM FixedAssetDepreciationSchedule d WHERE d.organizationId = :orgId "
                                + "AND d.periodEndDate BETWEEN :start AND :end AND d.status = :status", Long.class)
                .setParameter("orgId", orgId)
                .setParameter("start", p.getStartDate())
                .setParameter("end", p.getEndDate())
                .setParameter("status", DepreciationScheduleStatus.PLANNED)
                .getSingleResult();
        return new PeriodCloseCheck.CheckResult(
                "FA_PLANNED_DEPRECIATION",
                "Unposted Depreciation Schedules",
                "Verify whether planned fixed-asset depreciation schedules for this period should be posted.",
                "FIXED_ASSETS",
                PeriodCloseSeverity.WARNING,
                count == 0 ? PeriodCloseItemStatus.PASS : PeriodCloseItemStatus.WARNING,
                (int) count,
                count == 0 ? "No unposted planned depreciation schedules." : count + " planned depreciation schedule line(s) not yet posted."
        );
    }

    private PeriodCloseCheck.CheckResult checkUnfinalizedPayrollRuns(UUID orgId, AccountingPeriod p) {
        long count = em.createQuery(
                        "SELECT COUNT(r) FROM PayrollRun r, PayrollPeriod pp "
                                + "WHERE r.payrollPeriodId = pp.id AND r.organizationId = :orgId AND pp.organizationId = :orgId "
                                + "AND pp.periodStart <= :end AND pp.periodEnd >= :start "
                                + "AND r.status NOT IN (:finalized, :cancelled)", Long.class)
                .setParameter("orgId", orgId)
                .setParameter("start", p.getStartDate())
                .setParameter("end", p.getEndDate())
                .setParameter("finalized", PayrollRunStatus.FINALIZED)
                .setParameter("cancelled", PayrollRunStatus.CANCELLED)
                .getSingleResult();
        return new PeriodCloseCheck.CheckResult(
                "PAY_UNFINALIZED_RUNS",
                "Unfinalized Payroll Runs",
                "Payroll runs overlapping this period must be finalized or cancelled before closing.",
                "PAYROLL",
                PeriodCloseSeverity.BLOCKER,
                count == 0 ? PeriodCloseItemStatus.PASS : PeriodCloseItemStatus.FAIL,
                (int) count,
                count == 0 ? "No unfinalized payroll runs." : count + " payroll run(s) remain unfinalized (salary details omitted)."
        );
    }

    private PeriodCloseCheck.CheckResult checkPendingExpenseApprovals(UUID orgId, AccountingPeriod p) {
        long count = em.createQuery(
                        "SELECT COUNT(e) FROM ExpenseClaim e WHERE e.organizationId = :orgId "
                                + "AND e.claimDate BETWEEN :start AND :end AND e.status IN (:draft, :submitted)", Long.class)
                .setParameter("orgId", orgId)
                .setParameter("start", p.getStartDate())
                .setParameter("end", p.getEndDate())
                .setParameter("draft", ExpenseClaimStatus.DRAFT)
                .setParameter("submitted", ExpenseClaimStatus.SUBMITTED)
                .getSingleResult();
        return new PeriodCloseCheck.CheckResult(
                "EXP_PENDING_APPROVAL",
                "Pending Expense Claims",
                "Review draft or submitted employee expense claims dated in this period.",
                "EXPENSES",
                PeriodCloseSeverity.WARNING,
                count == 0 ? PeriodCloseItemStatus.PASS : PeriodCloseItemStatus.WARNING,
                (int) count,
                count == 0 ? "No pending expense claims." : count + " draft/submitted expense claim(s) awaiting review."
        );
    }

    private PeriodCloseCheck.CheckResult checkApprovedUnaccruedExpenses(UUID orgId, AccountingPeriod p) {
        long count = em.createQuery(
                        "SELECT COUNT(e) FROM ExpenseClaim e WHERE e.organizationId = :orgId "
                                + "AND e.claimDate BETWEEN :start AND :end AND e.status = :approved "
                                + "AND NOT EXISTS (SELECT 1 FROM ExpenseAccountingRecord a "
                                + "WHERE a.organizationId = :orgId AND a.expenseClaimId = e.id AND a.accountingStatus = :posted)", Long.class)
                .setParameter("orgId", orgId)
                .setParameter("start", p.getStartDate())
                .setParameter("end", p.getEndDate())
                .setParameter("approved", ExpenseClaimStatus.APPROVED)
                .setParameter("posted", ExpenseAccountingStatus.POSTED)
                .getSingleResult();
        return new PeriodCloseCheck.CheckResult(
                "EXP_APPROVED_UNACCRUED",
                "Approved Unaccrued Expenses",
                "Approved expense claims that have not yet been accrued to the General Ledger (distinct from payment).",
                "EXPENSES",
                PeriodCloseSeverity.WARNING,
                count == 0 ? PeriodCloseItemStatus.PASS : PeriodCloseItemStatus.WARNING,
                (int) count,
                count == 0 ? "All approved expenses are accrued." : count + " approved expense claim(s) await GL accrual."
        );
    }

    private PeriodCloseCheck.CheckResult checkInventoryInfo(UUID orgId, AccountingPeriod p) {
        return new PeriodCloseCheck.CheckResult(
                "INV_PERIOD_CLOSE_INFO",
                "Inventory Valuation Model",
                "Inventory uses continuous FIFO/WAC valuation; a dedicated period-end stock-closing lock is not yet implemented.",
                "INVENTORY",
                PeriodCloseSeverity.INFO,
                PeriodCloseItemStatus.PASS,
                0,
                "Informational: no period-specific stock-closing process is enforced in the current platform."
        );
    }
}
