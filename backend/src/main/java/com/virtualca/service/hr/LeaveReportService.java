package com.virtualca.service.hr;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class LeaveReportService {

    @PersistenceContext
    private EntityManager em;

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getBalanceSummary(UUID orgId, int leaveYear, UUID departmentId, UUID leaveTypeId) {
        StringBuilder sql = new StringBuilder("""
                SELECT lt.code, lt.name, COUNT(DISTINCT b.employee_id),
                       COALESCE(SUM(b.opening_balance), 0), COALESCE(SUM(b.accrued_days), 0),
                       COALESCE(SUM(b.used_days), 0), COALESCE(SUM(b.pending_days), 0),
                       COALESCE(SUM(b.lapsed_days), 0), COALESCE(SUM(b.closing_balance - b.pending_days), 0)
                FROM leave_balance b
                JOIN leave_type lt ON lt.organization_id = b.organization_id AND lt.id = b.leave_type_id
                JOIN employee e ON e.organization_id = b.organization_id AND e.id = b.employee_id
                WHERE b.organization_id = :orgId AND b.leave_year = :year
                """);
        Map<String, Object> params = new HashMap<>();
        params.put("orgId", orgId);
        params.put("year", leaveYear);
        if (departmentId != null) { sql.append(" AND e.department_id = :deptId "); params.put("deptId", departmentId); }
        if (leaveTypeId != null) { sql.append(" AND b.leave_type_id = :ltId "); params.put("ltId", leaveTypeId); }
        sql.append(" GROUP BY lt.code, lt.name ORDER BY lt.code ASC ");

        Query q = em.createNativeQuery(sql.toString());
        params.forEach(q::setParameter);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = q.getResultList();
        return rows.stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("leaveTypeCode", str(r[0]));
            m.put("leaveTypeName", str(r[1]));
            m.put("employeeCount", toLong(r[2]));
            m.put("openingDays", toBd(r[3]));
            m.put("accruedDays", toBd(r[4]));
            m.put("usedDays", toBd(r[5]));
            m.put("pendingDays", toBd(r[6]));
            m.put("lapsedDays", toBd(r[7]));
            m.put("availableDays", toBd(r[8]));
            return m;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getDepartmentUtilization(UUID orgId, LocalDate fromDate, LocalDate toDate) {
        StringBuilder sql = new StringBuilder("""
                SELECT COALESCE(d.code, 'UNASSIGNED'), COALESCE(d.name, 'Unassigned'),
                       COUNT(DISTINCT a.employee_id),
                       COUNT(DISTINCT CASE WHEN a.status = 'APPROVED' THEN a.id END),
                       COALESCE(SUM(CASE WHEN a.status = 'APPROVED' THEN a.total_days ELSE 0 END), 0),
                       COALESCE(SUM(CASE WHEN a.status = 'SUBMITTED' THEN a.total_days ELSE 0 END), 0)
                FROM leave_application a
                JOIN employee e ON e.organization_id = a.organization_id AND e.id = a.employee_id
                LEFT JOIN department d ON d.organization_id = e.organization_id AND d.id = e.department_id
                WHERE a.organization_id = :orgId
                """);
        Map<String, Object> params = new HashMap<>();
        params.put("orgId", orgId);
        if (fromDate != null) { sql.append(" AND a.end_date >= :fromDate "); params.put("fromDate", fromDate); }
        if (toDate != null) { sql.append(" AND a.start_date <= :toDate "); params.put("toDate", toDate); }
        sql.append(" GROUP BY d.code, d.name ORDER BY COALESCE(d.name, 'Unassigned') ASC ");

        Query q = em.createNativeQuery(sql.toString());
        params.forEach(q::setParameter);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = q.getResultList();
        return rows.stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("departmentCode", str(r[0]));
            m.put("departmentName", str(r[1]));
            m.put("employeeCount", toLong(r[2]));
            m.put("approvedCount", toLong(r[3]));
            m.put("approvedDays", toBd(r[4]));
            m.put("pendingDays", toBd(r[5]));
            return m;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getEmployeeUtilization(UUID orgId, LocalDate fromDate, LocalDate toDate) {
        StringBuilder sql = new StringBuilder("""
                SELECT e.employee_code, CONCAT(e.first_name, ' ', e.last_name),
                       COALESCE(d.name, 'Unassigned'),
                       COUNT(DISTINCT CASE WHEN a.status = 'APPROVED' THEN a.id END),
                       COALESCE(SUM(CASE WHEN a.status = 'APPROVED' THEN a.total_days ELSE 0 END), 0),
                       COALESCE(SUM(CASE WHEN a.status = 'SUBMITTED' THEN a.total_days ELSE 0 END), 0)
                FROM leave_application a
                JOIN employee e ON e.organization_id = a.organization_id AND e.id = a.employee_id
                LEFT JOIN department d ON d.organization_id = e.organization_id AND d.id = e.department_id
                WHERE a.organization_id = :orgId
                """);
        Map<String, Object> params = new HashMap<>();
        params.put("orgId", orgId);
        if (fromDate != null) { sql.append(" AND a.end_date >= :fromDate "); params.put("fromDate", fromDate); }
        if (toDate != null) { sql.append(" AND a.start_date <= :toDate "); params.put("toDate", toDate); }
        sql.append(" GROUP BY e.employee_code, e.first_name, e.last_name, d.name ORDER BY e.employee_code ASC ");

        Query q = em.createNativeQuery(sql.toString());
        params.forEach(q::setParameter);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = q.getResultList();
        return rows.stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("employeeCode", str(r[0]));
            m.put("employeeName", str(r[1]));
            m.put("departmentName", str(r[2]));
            m.put("approvedCount", toLong(r[3]));
            m.put("approvedDays", toBd(r[4]));
            m.put("pendingDays", toBd(r[5]));
            return m;
        }).toList();
    }

    private long toLong(Object o) { return o == null ? 0L : ((Number) o).longValue(); }
    private String str(Object o) { return o != null ? o.toString() : null; }
    private BigDecimal toBd(Object o) {
        if (o == null) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return (o instanceof BigDecimal bd ? bd : new BigDecimal(o.toString())).setScale(2, RoundingMode.HALF_UP);
    }
}
