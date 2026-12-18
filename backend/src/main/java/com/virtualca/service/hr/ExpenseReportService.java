package com.virtualca.service.hr;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.hr.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.FinancialYear;
import com.virtualca.model.hr.ExpenseAccountingStatus;
import com.virtualca.model.hr.ExpenseClaimStatus;
import com.virtualca.model.hr.ExpenseReimbursementStatus;
import com.virtualca.repository.accounting.FinancialYearRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class ExpenseReportService {

    public static final String AGING_BASIS = "ACCRUAL_POSTING_DATE_OR_APPROVED_DATE";

    @PersistenceContext
    private EntityManager em;

    private final FinancialYearRepository financialYearRepository;

    public ExpenseReportService(FinancialYearRepository financialYearRepository) {
        this.financialYearRepository = financialYearRepository;
    }

    // Package-private setter for unit tests
    void setEntityManager(EntityManager em) {
        this.em = em;
    }

    public record DateWindow(LocalDate fromDate, LocalDate toDate) {}

    public DateWindow resolveDateWindow(UUID orgId, UUID financialYearId, LocalDate fromDate, LocalDate toDate) {
        LocalDate effFrom = fromDate;
        LocalDate effTo = toDate;
        if (financialYearId != null) {
            FinancialYear fy = financialYearRepository.findById(financialYearId)
                    .filter(f -> orgId.equals(f.getOrganizationId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Financial year not found"));
            if (effFrom == null || effFrom.isBefore(fy.getStartDate())) {
                effFrom = fy.getStartDate();
            }
            if (effTo == null || effTo.isAfter(fy.getEndDate())) {
                effTo = fy.getEndDate();
            }
        }
        if (effFrom != null && effTo != null && effFrom.isAfter(effTo)) {
            throw new IllegalArgumentException("fromDate cannot be after toDate");
        }
        return new DateWindow(effFrom, effTo);
    }

    @Transactional(readOnly = true)
    public ExpenseSummaryReportResponse getSummaryReport(
            UUID orgId, UUID financialYearId, LocalDate fromDate, LocalDate toDate,
            UUID employeeId, UUID departmentId, UUID categoryId,
            ExpenseClaimStatus status, ExpenseAccountingStatus accrualStatus,
            ExpenseReimbursementStatus reimbursementStatus) {

        DateWindow win = resolveDateWindow(orgId, financialYearId, fromDate, toDate);
        StringBuilder where = new StringBuilder(" WHERE c.organization_id = :orgId ");
        Map<String, Object> params = buildCommonFilters(orgId, win, employeeId, departmentId, categoryId, status, accrualStatus, reimbursementStatus, where);

        String sql = """
                SELECT
                    COUNT(DISTINCT CASE WHEN c.status IN ('SUBMITTED','APPROVED','ACCRUED','PARTIALLY_PAID','PAID') THEN c.id END),
                    COUNT(DISTINCT CASE WHEN c.status IN ('APPROVED','ACCRUED','PARTIALLY_PAID','PAID') THEN c.id END),
                    COUNT(DISTINCT CASE WHEN c.status = 'REJECTED' THEN c.id END),
                    COUNT(DISTINCT CASE WHEN c.status IN ('ACCRUED','PARTIALLY_PAID','PAID') THEN c.id END),
                    COUNT(DISTINCT CASE WHEN c.status = 'PARTIALLY_PAID' THEN c.id END),
                    COUNT(DISTINCT CASE WHEN c.status = 'PAID' THEN c.id END),
                    COALESCE(SUM(CASE WHEN c.status IN ('SUBMITTED','APPROVED','ACCRUED','PARTIALLY_PAID','PAID') THEN c.total_amount ELSE 0 END), 0),
                    COALESCE(SUM(CASE WHEN c.status IN ('APPROVED','ACCRUED','PARTIALLY_PAID','PAID') THEN c.total_amount ELSE 0 END), 0),
                    COALESCE(SUM(CASE WHEN ear.accounting_status = 'POSTED' THEN ear.accrued_amount ELSE 0 END), 0),
                    COALESCE(SUM(COALESCE(paid.sum_paid, 0)), 0),
                    COUNT(DISTINCT CASE WHEN ear.accounting_status = 'REVERSED' THEN ear.id END),
                    COALESCE(SUM(CASE WHEN ear.accounting_status = 'REVERSED' THEN ear.accrued_amount ELSE 0 END), 0)
                FROM expense_claim c
                JOIN employee e ON e.organization_id = c.organization_id AND e.id = c.employee_id
                LEFT JOIN expense_accounting_record ear ON ear.organization_id = c.organization_id AND ear.expense_claim_id = c.id
                LEFT JOIN (
                    SELECT organization_id, expense_claim_id, SUM(payment_amount) AS sum_paid
                    FROM expense_reimbursement_allocation
                    WHERE organization_id = :orgId AND status = 'POSTED'
                    GROUP BY organization_id, expense_claim_id
                ) paid ON paid.organization_id = c.organization_id AND paid.expense_claim_id = c.id
                """ + where;

        Query q = em.createNativeQuery(sql);
        params.forEach(q::setParameter);
        Object[] row = (Object[]) q.getSingleResult();

        ExpenseSummaryReportResponse resp = new ExpenseSummaryReportResponse();
        resp.setTotalClaimsSubmitted(toLong(row[0]));
        resp.setTotalClaimsApproved(toLong(row[1]));
        resp.setTotalClaimsRejected(toLong(row[2]));
        resp.setTotalClaimsAccrued(toLong(row[3]));
        resp.setTotalClaimsPartiallyPaid(toLong(row[4]));
        resp.setTotalClaimsPaid(toLong(row[5]));
        resp.setTotalSubmittedAmount(toBigDecimal(row[6]));
        resp.setTotalApprovedAmount(toBigDecimal(row[7]));
        BigDecimal accrued = toBigDecimal(row[8]);
        BigDecimal paid = toBigDecimal(row[9]);
        resp.setTotalAccruedAmount(accrued);
        resp.setTotalPaidAmount(paid);
        resp.setTotalOutstandingPayable(accrued.subtract(paid).max(BigDecimal.ZERO));
        resp.setTotalReversedAccrualsCount(toLong(row[10]));
        resp.setTotalReversedAccrualsAmount(toBigDecimal(row[11]));

        String revPaySql = """
                SELECT COUNT(a.id), COALESCE(SUM(a.payment_amount), 0)
                FROM expense_reimbursement_allocation a
                JOIN expense_claim c ON c.organization_id = a.organization_id AND c.id = a.expense_claim_id
                JOIN employee e ON e.organization_id = c.organization_id AND e.id = c.employee_id
                LEFT JOIN expense_accounting_record ear ON ear.organization_id = c.organization_id AND ear.expense_claim_id = c.id
                """ + where + " AND a.status = 'REVERSED' ";
        Query revQ = em.createNativeQuery(revPaySql);
        params.forEach(revQ::setParameter);
        Object[] revRow = (Object[]) revQ.getSingleResult();
        resp.setTotalReversedPaymentsCount(toLong(revRow[0]));
        resp.setTotalReversedPaymentsAmount(toBigDecimal(revRow[1]));

        return resp;
    }

    @Transactional(readOnly = true)
    public List<ExpenseGroupReportRow> getCategoryReport(
            UUID orgId, UUID financialYearId, LocalDate fromDate, LocalDate toDate,
            UUID employeeId, UUID departmentId, UUID categoryId, ExpenseClaimStatus status) {

        DateWindow win = resolveDateWindow(orgId, financialYearId, fromDate, toDate);
        StringBuilder where = new StringBuilder(" WHERE c.organization_id = :orgId ");
        Map<String, Object> params = buildCommonFilters(orgId, win, employeeId, departmentId, categoryId, status, null, null, where);

        String sql = """
                SELECT
                    cat.id,
                    cat.code,
                    cat.name,
                    COUNT(DISTINCT c.id) AS claim_count,
                    COALESCE(SUM(CASE WHEN c.status IN ('SUBMITTED','APPROVED','ACCRUED','PARTIALLY_PAID','PAID') THEN l.amount ELSE 0 END), 0),
                    COALESCE(SUM(CASE WHEN c.status IN ('APPROVED','ACCRUED','PARTIALLY_PAID','PAID') THEN l.amount ELSE 0 END), 0),
                    COALESCE(SUM(CASE WHEN ear.accounting_status = 'POSTED' THEN l.amount ELSE 0 END), 0),
                    COALESCE(SUM(CASE WHEN ear.accounting_status = 'POSTED' AND c.total_amount > 0
                        THEN ROUND(l.amount * COALESCE(paid.sum_paid, 0) / c.total_amount, 4)
                        ELSE 0 END), 0)
                FROM expense_claim_line l
                JOIN expense_claim c ON c.organization_id = l.organization_id AND c.id = l.expense_claim_id
                JOIN expense_category cat ON cat.organization_id = l.organization_id AND cat.id = l.expense_category_id
                JOIN employee e ON e.organization_id = c.organization_id AND e.id = c.employee_id
                LEFT JOIN expense_accounting_record ear ON ear.organization_id = c.organization_id AND ear.expense_claim_id = c.id
                LEFT JOIN (
                    SELECT organization_id, expense_claim_id, SUM(payment_amount) AS sum_paid
                    FROM expense_reimbursement_allocation
                    WHERE organization_id = :orgId AND status = 'POSTED'
                    GROUP BY organization_id, expense_claim_id
                ) paid ON paid.organization_id = c.organization_id AND paid.expense_claim_id = c.id
                """ + where + """
                GROUP BY cat.id, cat.code, cat.name
                ORDER BY cat.code ASC
                """;

        Query q = em.createNativeQuery(sql);
        params.forEach(q::setParameter);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = q.getResultList();
        return rows.stream().map(r -> {
            ExpenseGroupReportRow out = new ExpenseGroupReportRow();
            out.setGroupId(toUuid(r[0]));
            out.setGroupCode(str(r[1]));
            out.setGroupName(str(r[2]));
            out.setClaimCount(toLong(r[3]));
            out.setSubmittedAmount(toBigDecimal(r[4]));
            out.setApprovedAmount(toBigDecimal(r[5]));
            BigDecimal accrued = toBigDecimal(r[6]);
            BigDecimal paid = toBigDecimal(r[7]);
            out.setAccruedAmount(accrued);
            out.setPaidAmount(paid);
            out.setOutstandingAmount(accrued.subtract(paid).max(BigDecimal.ZERO));
            return out;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<ExpenseGroupReportRow> getEmployeeReport(
            UUID orgId, UUID financialYearId, LocalDate fromDate, LocalDate toDate,
            UUID employeeId, UUID departmentId, UUID categoryId, ExpenseClaimStatus status) {

        DateWindow win = resolveDateWindow(orgId, financialYearId, fromDate, toDate);
        StringBuilder where = new StringBuilder(" WHERE c.organization_id = :orgId ");
        Map<String, Object> params = buildCommonFilters(orgId, win, employeeId, departmentId, categoryId, status, null, null, where);

        String sql = """
                SELECT
                    e.id,
                    e.employee_code,
                    CONCAT(e.first_name, ' ', e.last_name) AS emp_name,
                    COALESCE(d.name, 'Unassigned') AS dept_name,
                    COUNT(DISTINCT c.id) AS claim_count,
                    COALESCE(SUM(CASE WHEN c.status IN ('SUBMITTED','APPROVED','ACCRUED','PARTIALLY_PAID','PAID') THEN c.total_amount ELSE 0 END), 0),
                    COALESCE(SUM(CASE WHEN c.status IN ('APPROVED','ACCRUED','PARTIALLY_PAID','PAID') THEN c.total_amount ELSE 0 END), 0),
                    COALESCE(SUM(CASE WHEN ear.accounting_status = 'POSTED' THEN ear.accrued_amount ELSE 0 END), 0),
                    COALESCE(SUM(COALESCE(paid.sum_paid, 0)), 0)
                FROM expense_claim c
                JOIN employee e ON e.organization_id = c.organization_id AND e.id = c.employee_id
                LEFT JOIN department d ON d.organization_id = e.organization_id AND d.id = e.department_id
                LEFT JOIN expense_accounting_record ear ON ear.organization_id = c.organization_id AND ear.expense_claim_id = c.id
                LEFT JOIN (
                    SELECT organization_id, expense_claim_id, SUM(payment_amount) AS sum_paid
                    FROM expense_reimbursement_allocation
                    WHERE organization_id = :orgId AND status = 'POSTED'
                    GROUP BY organization_id, expense_claim_id
                ) paid ON paid.organization_id = c.organization_id AND paid.expense_claim_id = c.id
                """ + where + """
                GROUP BY e.id, e.employee_code, e.first_name, e.last_name, d.name
                ORDER BY e.employee_code ASC
                """;

        Query q = em.createNativeQuery(sql);
        params.forEach(q::setParameter);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = q.getResultList();
        return rows.stream().map(r -> {
            ExpenseGroupReportRow out = new ExpenseGroupReportRow();
            out.setGroupId(toUuid(r[0]));
            out.setGroupCode(str(r[1]));
            out.setGroupName(str(r[2]));
            out.setSecondaryLabel(str(r[3]));
            out.setClaimCount(toLong(r[4]));
            out.setSubmittedAmount(toBigDecimal(r[5]));
            out.setApprovedAmount(toBigDecimal(r[6]));
            BigDecimal accrued = toBigDecimal(r[7]);
            BigDecimal paid = toBigDecimal(r[8]);
            out.setAccruedAmount(accrued);
            out.setPaidAmount(paid);
            out.setOutstandingAmount(accrued.subtract(paid).max(BigDecimal.ZERO));
            return out;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<ExpenseGroupReportRow> getDepartmentReport(
            UUID orgId, UUID financialYearId, LocalDate fromDate, LocalDate toDate,
            UUID departmentId, UUID categoryId, ExpenseClaimStatus status) {

        DateWindow win = resolveDateWindow(orgId, financialYearId, fromDate, toDate);
        StringBuilder where = new StringBuilder(" WHERE c.organization_id = :orgId ");
        Map<String, Object> params = buildCommonFilters(orgId, win, null, departmentId, categoryId, status, null, null, where);

        String sql = """
                SELECT
                    d.id,
                    COALESCE(d.code, 'UNASSIGNED'),
                    COALESCE(d.name, 'Unassigned'),
                    COUNT(DISTINCT e.id) AS emp_count,
                    COUNT(DISTINCT c.id) AS claim_count,
                    COALESCE(SUM(CASE WHEN c.status IN ('SUBMITTED','APPROVED','ACCRUED','PARTIALLY_PAID','PAID') THEN c.total_amount ELSE 0 END), 0),
                    COALESCE(SUM(CASE WHEN c.status IN ('APPROVED','ACCRUED','PARTIALLY_PAID','PAID') THEN c.total_amount ELSE 0 END), 0),
                    COALESCE(SUM(CASE WHEN ear.accounting_status = 'POSTED' THEN ear.accrued_amount ELSE 0 END), 0),
                    COALESCE(SUM(COALESCE(paid.sum_paid, 0)), 0)
                FROM expense_claim c
                JOIN employee e ON e.organization_id = c.organization_id AND e.id = c.employee_id
                LEFT JOIN department d ON d.organization_id = e.organization_id AND d.id = e.department_id
                LEFT JOIN expense_accounting_record ear ON ear.organization_id = c.organization_id AND ear.expense_claim_id = c.id
                LEFT JOIN (
                    SELECT organization_id, expense_claim_id, SUM(payment_amount) AS sum_paid
                    FROM expense_reimbursement_allocation
                    WHERE organization_id = :orgId AND status = 'POSTED'
                    GROUP BY organization_id, expense_claim_id
                ) paid ON paid.organization_id = c.organization_id AND paid.expense_claim_id = c.id
                """ + where + """
                GROUP BY d.id, d.code, d.name
                ORDER BY COALESCE(d.name, 'Unassigned') ASC
                """;

        Query q = em.createNativeQuery(sql);
        params.forEach(q::setParameter);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = q.getResultList();
        return rows.stream().map(r -> {
            ExpenseGroupReportRow out = new ExpenseGroupReportRow();
            out.setGroupId(toUuid(r[0]));
            out.setGroupCode(str(r[1]));
            out.setGroupName(str(r[2]));
            out.setEmployeeCount(toLong(r[3]));
            out.setClaimCount(toLong(r[4]));
            out.setSubmittedAmount(toBigDecimal(r[5]));
            out.setApprovedAmount(toBigDecimal(r[6]));
            BigDecimal accrued = toBigDecimal(r[7]);
            BigDecimal paid = toBigDecimal(r[8]);
            out.setAccruedAmount(accrued);
            out.setPaidAmount(paid);
            out.setOutstandingAmount(accrued.subtract(paid).max(BigDecimal.ZERO));
            return out;
        }).toList();
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<ExpenseClaimRegisterRow> getClaimRegister(
            UUID orgId, UUID financialYearId, LocalDate fromDate, LocalDate toDate,
            UUID employeeId, UUID departmentId, UUID categoryId,
            ExpenseClaimStatus status, ExpenseAccountingStatus accrualStatus,
            ExpenseReimbursementStatus reimbursementStatus, String search,
            String sortBy, String sortDir, int page, int size) {

        int safePage = Math.max(0, page);
        int safeSize = Math.min(200, Math.max(1, size));
        DateWindow win = resolveDateWindow(orgId, financialYearId, fromDate, toDate);
        StringBuilder where = new StringBuilder(" WHERE c.organization_id = :orgId ");
        Map<String, Object> params = buildCommonFilters(orgId, win, employeeId, departmentId, categoryId, status, accrualStatus, reimbursementStatus, where);

        if (search != null && !search.isBlank()) {
            where.append(" AND (LOWER(c.claim_number) LIKE :search OR LOWER(e.employee_code) LIKE :search OR LOWER(CONCAT(e.first_name, ' ', e.last_name)) LIKE :search) ");
            params.put("search", "%" + search.trim().toLowerCase(Locale.ROOT) + "%");
        }

        String fromClause = """
                FROM expense_claim c
                JOIN employee e ON e.organization_id = c.organization_id AND e.id = c.employee_id
                LEFT JOIN department d ON d.organization_id = e.organization_id AND d.id = e.department_id
                LEFT JOIN expense_accounting_record ear ON ear.organization_id = c.organization_id AND ear.expense_claim_id = c.id
                LEFT JOIN journal_entry je ON je.organization_id = ear.organization_id AND je.id = ear.journal_entry_id
                LEFT JOIN (
                    SELECT organization_id, expense_claim_id, SUM(payment_amount) AS sum_paid
                    FROM expense_reimbursement_allocation
                    WHERE organization_id = :orgId AND status = 'POSTED'
                    GROUP BY organization_id, expense_claim_id
                ) paid ON paid.organization_id = c.organization_id AND paid.expense_claim_id = c.id
                """;

        Query countQ = em.createNativeQuery("SELECT COUNT(c.id) " + fromClause + where);
        params.forEach(countQ::setParameter);
        long totalElements = toLong(countQ.getSingleResult());

        String orderCol = switch (sortBy != null ? sortBy : "claimDate") {
            case "claimNumber" -> "c.claim_number";
            case "totalAmount" -> "c.total_amount";
            case "status" -> "c.status";
            default -> "c.claim_date";
        };
        String dir = "ASC".equalsIgnoreCase(sortDir) ? "ASC" : "DESC";

        String selectSql = """
                SELECT
                    c.id, c.claim_number, e.id, e.employee_code, CONCAT(e.first_name, ' ', e.last_name),
                    COALESCE(d.name, 'Unassigned'), c.claim_date, c.submitted_at, c.total_amount, c.status,
                    c.approved_by, c.approved_at, c.rejection_reason,
                    ear.accounting_status, je.entry_number,
                    CASE WHEN ear.accounting_status = 'POSTED' THEN ear.accrued_amount ELSE 0 END,
                    COALESCE(paid.sum_paid, 0)
                """ + fromClause + where + " ORDER BY " + orderCol + " " + dir + ", c.created_at DESC LIMIT :limit OFFSET :offset";

        Query dataQ = em.createNativeQuery(selectSql);
        params.forEach(dataQ::setParameter);
        dataQ.setParameter("limit", safeSize);
        dataQ.setParameter("offset", safePage * safeSize);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = dataQ.getResultList();
        List<ExpenseClaimRegisterRow> content = rows.stream().map(this::mapRegisterRow).toList();
        int totalPages = safeSize > 0 ? (int) Math.ceil((double) totalElements / safeSize) : 0;
        boolean last = (long) (safePage + 1) * safeSize >= totalElements;
        return new PaginatedResponse<>(content, safePage, safeSize, totalElements, totalPages, last);
    }

    @Transactional(readOnly = true)
    public ExpenseAgingReportResponse getAgingReport(
            UUID orgId, LocalDate asOfDate, UUID employeeId, UUID departmentId, UUID categoryId) {
        LocalDate refDate = asOfDate != null ? asOfDate : LocalDate.now();
        StringBuilder where = new StringBuilder(" WHERE c.organization_id = :orgId AND ear.accounting_status = 'POSTED' ");
        Map<String, Object> params = buildCommonFilters(orgId, new DateWindow(null, null), employeeId, departmentId, categoryId, null, null, null, where);

        String sql = """
                SELECT
                    c.id, c.claim_number, e.id, e.employee_code, CONCAT(e.first_name, ' ', e.last_name),
                    COALESCE(d.name, 'Unassigned'), c.claim_date, c.submitted_at, c.total_amount, c.status,
                    c.approved_by, c.approved_at, c.rejection_reason,
                    ear.accounting_status, je.entry_number, ear.accrued_amount, COALESCE(paid.sum_paid, 0),
                    COALESCE(ear.posting_date, CAST(c.approved_at AS DATE), c.claim_date) AS basis_date
                FROM expense_claim c
                JOIN employee e ON e.organization_id = c.organization_id AND e.id = c.employee_id
                LEFT JOIN department d ON d.organization_id = e.organization_id AND d.id = e.department_id
                JOIN expense_accounting_record ear ON ear.organization_id = c.organization_id AND ear.expense_claim_id = c.id
                LEFT JOIN journal_entry je ON je.organization_id = ear.organization_id AND je.id = ear.journal_entry_id
                LEFT JOIN (
                    SELECT organization_id, expense_claim_id, SUM(payment_amount) AS sum_paid
                    FROM expense_reimbursement_allocation
                    WHERE organization_id = :orgId AND status = 'POSTED'
                    GROUP BY organization_id, expense_claim_id
                ) paid ON paid.organization_id = c.organization_id AND paid.expense_claim_id = c.id
                """ + where + " AND (ear.accrued_amount - COALESCE(paid.sum_paid, 0)) > 0 ORDER BY basis_date ASC";

        Query q = em.createNativeQuery(sql);
        params.forEach(q::setParameter);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = q.getResultList();

        long b0Count = 0, b1Count = 0, b2Count = 0, b3Count = 0;
        BigDecimal b0Amt = BigDecimal.ZERO, b1Amt = BigDecimal.ZERO, b2Amt = BigDecimal.ZERO, b3Amt = BigDecimal.ZERO;
        List<ExpenseClaimRegisterRow> items = new ArrayList<>();

        for (Object[] r : rows) {
            ExpenseClaimRegisterRow item = mapRegisterRow(r);
            BigDecimal out = item.getOutstandingAmount();
            if (out.compareTo(BigDecimal.ZERO) <= 0) continue;
            items.add(item);

            LocalDate basisDate = toLocalDate(r[17]);
            long days = basisDate != null ? Math.max(0, ChronoUnit.DAYS.between(basisDate, refDate)) : 0;
            if (days <= 30) {
                b0Count++; b0Amt = b0Amt.add(out);
            } else if (days <= 60) {
                b1Count++; b1Amt = b1Amt.add(out);
            } else if (days <= 90) {
                b2Count++; b2Amt = b2Amt.add(out);
            } else {
                b3Count++; b3Amt = b3Amt.add(out);
            }
        }

        ExpenseAgingReportResponse resp = new ExpenseAgingReportResponse();
        resp.setAsOfDate(refDate);
        resp.setAgingBasis(AGING_BASIS);
        resp.setTotalOutstandingPayable(b0Amt.add(b1Amt).add(b2Amt).add(b3Amt));
        resp.setBuckets(List.of(
                new ExpenseAgingBucketRow("0-30 days", b0Count, b0Amt),
                new ExpenseAgingBucketRow("31-60 days", b1Count, b1Amt),
                new ExpenseAgingBucketRow("61-90 days", b2Count, b2Amt),
                new ExpenseAgingBucketRow("90+ days", b3Count, b3Amt)
        ));
        resp.setClaims(items);
        return resp;
    }

    @Transactional(readOnly = true)
    public ExpenseAccountingReconciliationResponse getAccountingReconciliation(
            UUID orgId, UUID financialYearId, LocalDate fromDate, LocalDate toDate) {
        DateWindow win = resolveDateWindow(orgId, financialYearId, fromDate, toDate);
        StringBuilder dateFilter = new StringBuilder();
        Map<String, Object> params = new HashMap<>();
        params.put("orgId", orgId);
        if (win.fromDate() != null) {
            dateFilter.append(" AND c.claim_date >= :fromDate ");
            params.put("fromDate", win.fromDate());
        }
        if (win.toDate() != null) {
            dateFilter.append(" AND c.claim_date <= :toDate ");
            params.put("toDate", win.toDate());
        }

        String summarySql = """
                SELECT
                    COUNT(DISTINCT CASE WHEN c.status = 'APPROVED' AND (ear.id IS NULL OR ear.accounting_status = 'REVERSED') THEN c.id END),
                    COALESCE(SUM(CASE WHEN c.status = 'APPROVED' AND (ear.id IS NULL OR ear.accounting_status = 'REVERSED') THEN c.total_amount ELSE 0 END), 0),
                    COUNT(DISTINCT CASE WHEN ear.accounting_status = 'POSTED' THEN ear.id END),
                    COALESCE(SUM(CASE WHEN ear.accounting_status = 'POSTED' THEN ear.accrued_amount ELSE 0 END), 0),
                    COUNT(DISTINCT CASE WHEN ear.accounting_status = 'REVERSED' THEN ear.id END),
                    COALESCE(SUM(CASE WHEN ear.accounting_status = 'REVERSED' THEN ear.accrued_amount ELSE 0 END), 0)
                FROM expense_claim c
                LEFT JOIN expense_accounting_record ear ON ear.organization_id = c.organization_id AND ear.expense_claim_id = c.id
                WHERE c.organization_id = :orgId
                """ + dateFilter;

        Query sq = em.createNativeQuery(summarySql);
        params.forEach(sq::setParameter);
        Object[] sRow = (Object[]) sq.getSingleResult();

        String allocSql = """
                SELECT
                    COUNT(CASE WHEN a.status = 'POSTED' THEN a.id END),
                    COALESCE(SUM(CASE WHEN a.status = 'POSTED' THEN a.payment_amount ELSE 0 END), 0),
                    COUNT(CASE WHEN a.status = 'REVERSED' THEN a.id END),
                    COALESCE(SUM(CASE WHEN a.status = 'REVERSED' THEN a.payment_amount ELSE 0 END), 0)
                FROM expense_reimbursement_allocation a
                JOIN expense_claim c ON c.organization_id = a.organization_id AND c.id = a.expense_claim_id
                WHERE a.organization_id = :orgId
                """ + dateFilter;

        Query aq = em.createNativeQuery(allocSql);
        params.forEach(aq::setParameter);
        Object[] aRow = (Object[]) aq.getSingleResult();

        ExpenseAccountingReconciliationResponse resp = new ExpenseAccountingReconciliationResponse();
        resp.setApprovedAwaitingAccrualCount(toLong(sRow[0]));
        resp.setApprovedAwaitingAccrualAmount(toBigDecimal(sRow[1]));
        BigDecimal postedAccruals = toBigDecimal(sRow[3]);
        resp.setPostedAccrualsCount(toLong(sRow[2]));
        resp.setPostedAccrualsAmount(postedAccruals);
        resp.setReversedAccrualsCount(toLong(sRow[4]));
        resp.setReversedAccrualsAmount(toBigDecimal(sRow[5]));
        BigDecimal postedAllocs = toBigDecimal(aRow[1]);
        resp.setPostedAllocationsCount(toLong(aRow[0]));
        resp.setPostedAllocationsAmount(postedAllocs);
        resp.setReversedAllocationsCount(toLong(aRow[2]));
        resp.setReversedAllocationsAmount(toBigDecimal(aRow[3]));
        resp.setOutstandingPayable(postedAccruals.subtract(postedAllocs).max(BigDecimal.ZERO));

        // Mismatch detection (no mutation)
        List<ExpenseReconciliationMismatchRow> mismatches = new ArrayList<>();
        String mismatchSql = """
                SELECT
                    c.id, c.claim_number, c.status, ear.accounting_status, c.total_amount,
                    COALESCE(ear.accrued_amount, 0), COALESCE(paid.sum_paid, 0),
                    je.status AS je_status
                FROM expense_claim c
                LEFT JOIN expense_accounting_record ear ON ear.organization_id = c.organization_id AND ear.expense_claim_id = c.id
                LEFT JOIN journal_entry je ON je.organization_id = ear.organization_id AND je.id = ear.journal_entry_id
                LEFT JOIN (
                    SELECT organization_id, expense_claim_id, SUM(payment_amount) AS sum_paid
                    FROM expense_reimbursement_allocation
                    WHERE organization_id = :orgId AND status = 'POSTED'
                    GROUP BY organization_id, expense_claim_id
                ) paid ON paid.organization_id = c.organization_id AND paid.expense_claim_id = c.id
                WHERE c.organization_id = :orgId
                """ + dateFilter + " ORDER BY c.claim_date DESC";

        Query mq = em.createNativeQuery(mismatchSql);
        params.forEach(mq::setParameter);
        @SuppressWarnings("unchecked")
        List<Object[]> mRows = mq.getResultList();
        for (Object[] r : mRows) {
            UUID claimId = toUuid(r[0]);
            String claimNum = str(r[1]);
            ExpenseClaimStatus cStatus = ExpenseClaimStatus.valueOf(str(r[2]));
            ExpenseAccountingStatus aStatus = r[3] != null ? ExpenseAccountingStatus.valueOf(str(r[3])) : null;
            BigDecimal claimTotal = toBigDecimal(r[4]);
            BigDecimal accruedAmt = aStatus == ExpenseAccountingStatus.POSTED ? toBigDecimal(r[5]) : BigDecimal.ZERO;
            BigDecimal paidAmt = toBigDecimal(r[6]);
            BigDecimal outAmt = accruedAmt.subtract(paidAmt).max(BigDecimal.ZERO);
            String jeStatus = str(r[7]);

            if ((cStatus == ExpenseClaimStatus.ACCRUED || cStatus == ExpenseClaimStatus.PARTIALLY_PAID || cStatus == ExpenseClaimStatus.PAID)
                    && aStatus != ExpenseAccountingStatus.POSTED) {
                mismatches.add(buildMismatch(claimId, claimNum, cStatus, aStatus, claimTotal, accruedAmt, paidAmt, outAmt,
                        "MISSING_ACCOUNTING_RECORD", "Claim status expects a POSTED accounting record"));
            } else if (aStatus == ExpenseAccountingStatus.POSTED && cStatus != ExpenseClaimStatus.ACCRUED
                    && cStatus != ExpenseClaimStatus.PARTIALLY_PAID && cStatus != ExpenseClaimStatus.PAID) {
                mismatches.add(buildMismatch(claimId, claimNum, cStatus, aStatus, claimTotal, accruedAmt, paidAmt, outAmt,
                        "STATUS_MISMATCH", "POSTED accrual exists while claim status is " + cStatus));
            } else if (aStatus == ExpenseAccountingStatus.POSTED && accruedAmt.compareTo(claimTotal) != 0) {
                mismatches.add(buildMismatch(claimId, claimNum, cStatus, aStatus, claimTotal, accruedAmt, paidAmt, outAmt,
                        "CLAIM_ACCRUAL_TOTAL_MISMATCH", "Accrued amount differs from claim total"));
            } else if (aStatus == ExpenseAccountingStatus.POSTED && !"POSTED".equals(jeStatus)) {
                mismatches.add(buildMismatch(claimId, claimNum, cStatus, aStatus, claimTotal, accruedAmt, paidAmt, outAmt,
                        "JOURNAL_ENTRY_MISMATCH", "Linked journal entry status is " + jeStatus));
            } else if (cStatus == ExpenseClaimStatus.PAID && outAmt.compareTo(BigDecimal.ZERO) > 0) {
                mismatches.add(buildMismatch(claimId, claimNum, cStatus, aStatus, claimTotal, accruedAmt, paidAmt, outAmt,
                        "STATUS_MISMATCH", "Claim marked PAID with non-zero outstanding payable"));
            }
        }

        // Check allocation-voucher mismatches
        String voucherMismatchSql = """
                SELECT c.id, c.claim_number, c.status, ear.accounting_status, c.total_amount,
                       COALESCE(ear.accrued_amount, 0), a.payment_amount, v.status AS v_status, v.amount AS v_amount
                FROM expense_reimbursement_allocation a
                JOIN expense_claim c ON c.organization_id = a.organization_id AND c.id = a.expense_claim_id
                LEFT JOIN expense_accounting_record ear ON ear.organization_id = a.organization_id AND ear.id = a.expense_accounting_record_id
                LEFT JOIN accounting_voucher v ON v.organization_id = a.organization_id AND v.id = a.payment_voucher_id
                WHERE a.organization_id = :orgId AND a.status = 'POSTED'
                """ + dateFilter;
        Query vq = em.createNativeQuery(voucherMismatchSql);
        params.forEach(vq::setParameter);
        @SuppressWarnings("unchecked")
        List<Object[]> vRows = vq.getResultList();
        for (Object[] r : vRows) {
            String vStatus = str(r[7]);
            BigDecimal payAmt = toBigDecimal(r[6]);
            BigDecimal vAmt = r[8] != null ? toBigDecimal(r[8]) : null;
            if (!"POSTED".equals(vStatus) || vAmt == null || payAmt.compareTo(vAmt) != 0) {
                mismatches.add(buildMismatch(
                        toUuid(r[0]), str(r[1]), ExpenseClaimStatus.valueOf(str(r[2])),
                        r[3] != null ? ExpenseAccountingStatus.valueOf(str(r[3])) : null,
                        toBigDecimal(r[4]), toBigDecimal(r[5]), payAmt, BigDecimal.ZERO,
                        "ALLOCATION_VOUCHER_MISMATCH",
                        "Posted reimbursement allocation does not match voucher status/amount (" + vStatus + ")"));
            }
        }

        resp.setMismatches(mismatches);
        return resp;
    }

    private ExpenseReconciliationMismatchRow buildMismatch(UUID claimId, String claimNum, ExpenseClaimStatus cStatus,
                                                         ExpenseAccountingStatus aStatus, BigDecimal claimTotal,
                                                         BigDecimal accruedAmt, BigDecimal paidAmt, BigDecimal outAmt,
                                                         String type, String desc) {
        ExpenseReconciliationMismatchRow row = new ExpenseReconciliationMismatchRow();
        row.setClaimId(claimId);
        row.setClaimNumber(claimNum);
        row.setClaimStatus(cStatus);
        row.setAccountingStatus(aStatus);
        row.setClaimTotal(claimTotal);
        row.setAccruedAmount(accruedAmt);
        row.setPaidAmount(paidAmt);
        row.setOutstandingAmount(outAmt);
        row.setIssueType(type);
        row.setIssueDescription(desc);
        return row;
    }

    private ExpenseClaimRegisterRow mapRegisterRow(Object[] r) {
        ExpenseClaimRegisterRow row = new ExpenseClaimRegisterRow();
        row.setClaimId(toUuid(r[0]));
        row.setClaimNumber(str(r[1]));
        row.setEmployeeId(toUuid(r[2]));
        row.setEmployeeCode(str(r[3]));
        row.setEmployeeName(str(r[4]));
        row.setDepartmentName(str(r[5]));
        row.setClaimDate(toLocalDate(r[6]));
        row.setSubmittedAt(toOffsetDateTime(r[7]));
        row.setTotalAmount(toBigDecimal(r[8]));
        row.setStatus(ExpenseClaimStatus.valueOf(str(r[9])));
        row.setApprovedBy(toUuid(r[10]));
        row.setApprovedAt(toOffsetDateTime(r[11]));
        row.setRejectionReason(str(r[12]));
        row.setAccountingStatus(r[13] != null ? ExpenseAccountingStatus.valueOf(str(r[13])) : null);
        row.setJournalEntryNumber(str(r[14]));
        BigDecimal accrued = toBigDecimal(r[15]);
        BigDecimal paid = toBigDecimal(r[16]);
        BigDecimal out = accrued.subtract(paid).max(BigDecimal.ZERO);
        row.setAccruedAmount(accrued);
        row.setPaidAmount(paid);
        row.setOutstandingAmount(out);
        if (row.getAccountingStatus() != ExpenseAccountingStatus.POSTED) {
            row.setPaymentStatus("NOT_ACCRUED");
        } else if (out.compareTo(BigDecimal.ZERO) == 0 && accrued.compareTo(BigDecimal.ZERO) > 0) {
            row.setPaymentStatus("PAID");
        } else if (paid.compareTo(BigDecimal.ZERO) > 0) {
            row.setPaymentStatus("PARTIAL");
        } else {
            row.setPaymentStatus("UNPAID");
        }
        return row;
    }

    private Map<String, Object> buildCommonFilters(UUID orgId, DateWindow win,
                                                   UUID employeeId, UUID departmentId, UUID categoryId,
                                                   ExpenseClaimStatus status, ExpenseAccountingStatus accrualStatus,
                                                   ExpenseReimbursementStatus reimbursementStatus,
                                                   StringBuilder where) {
        Map<String, Object> params = new HashMap<>();
        params.put("orgId", orgId);
        if (win.fromDate() != null) {
            where.append(" AND c.claim_date >= :fromDate ");
            params.put("fromDate", win.fromDate());
        }
        if (win.toDate() != null) {
            where.append(" AND c.claim_date <= :toDate ");
            params.put("toDate", win.toDate());
        }
        if (employeeId != null) {
            where.append(" AND c.employee_id = :employeeId ");
            params.put("employeeId", employeeId);
        }
        if (departmentId != null) {
            where.append(" AND e.department_id = :departmentId ");
            params.put("departmentId", departmentId);
        }
        if (categoryId != null) {
            where.append(" AND EXISTS (SELECT 1 FROM expense_claim_line lx WHERE lx.organization_id = c.organization_id AND lx.expense_claim_id = c.id AND lx.expense_category_id = :categoryId) ");
            params.put("categoryId", categoryId);
        }
        if (status != null) {
            where.append(" AND c.status = :status ");
            params.put("status", status.name());
        }
        if (accrualStatus != null) {
            where.append(" AND ear.accounting_status = :accrualStatus ");
            params.put("accrualStatus", accrualStatus.name());
        }
        if (reimbursementStatus != null) {
            where.append(" AND EXISTS (SELECT 1 FROM expense_reimbursement_allocation ra WHERE ra.organization_id = c.organization_id AND ra.expense_claim_id = c.id AND ra.status = :reimbStatus) ");
            params.put("reimbStatus", reimbursementStatus.name());
        }
        return params;
    }

    private long toLong(Object o) {
        return o == null ? 0L : ((Number) o).longValue();
    }

    private BigDecimal toBigDecimal(Object o) {
        if (o == null) return BigDecimal.ZERO;
        if (o instanceof BigDecimal bd) return bd.setScale(4, RoundingMode.HALF_UP);
        return new BigDecimal(o.toString()).setScale(4, RoundingMode.HALF_UP);
    }

    private UUID toUuid(Object o) {
        if (o == null) return null;
        if (o instanceof UUID u) return u;
        return UUID.fromString(o.toString());
    }

    private String str(Object o) {
        return o != null ? o.toString() : null;
    }

    private LocalDate toLocalDate(Object o) {
        if (o == null) return null;
        if (o instanceof LocalDate ld) return ld;
        if (o instanceof Date d) return d.toLocalDate();
        return LocalDate.parse(o.toString());
    }

    private OffsetDateTime toOffsetDateTime(Object o) {
        if (o == null) return null;
        if (o instanceof OffsetDateTime odt) return odt;
        if (o instanceof java.sql.Timestamp ts) return ts.toInstant().atOffset(ZoneOffset.UTC);
        if (o instanceof java.time.Instant inst) return inst.atOffset(ZoneOffset.UTC);
        return null;
    }
}
