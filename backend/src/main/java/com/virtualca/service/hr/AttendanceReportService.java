package com.virtualca.service.hr;

import com.virtualca.model.hr.*;
import com.virtualca.repository.hr.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AttendanceReportService {

    private final AttendanceRecordRepository attendanceRepository;
    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;

    public AttendanceReportService(AttendanceRecordRepository attendanceRepository,
                                   EmployeeRepository employeeRepository,
                                   DepartmentRepository departmentRepository) {
        this.attendanceRepository = attendanceRepository;
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> departmentSummary(UUID orgId, LocalDate startDate, LocalDate endDate) {
        Map<UUID, Employee> empMap = employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(orgId).stream()
                .collect(Collectors.toMap(Employee::getId, e -> e));
        Map<UUID, String> deptNames = departmentRepository.findByOrganizationIdOrderByNameAsc(orgId).stream()
                .collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));

        List<AttendanceRecord> recs = attendanceRepository
                .findByOrganizationIdAndAttendanceDateBetweenOrderByAttendanceDateAscEmployeeIdAsc(orgId, startDate, endDate);

        Map<String, int[]> agg = new LinkedHashMap<>();
        for (AttendanceRecord r : recs) {
            Employee e = empMap.get(r.getEmployeeId());
            String dept = (e != null && e.getDepartmentId() != null)
                    ? deptNames.getOrDefault(e.getDepartmentId(), "Unassigned")
                    : "Unassigned";
            int[] c = agg.computeIfAbsent(dept, k -> new int[8]);
            switch (r.getStatus()) {
                case PRESENT -> c[0]++;
                case ABSENT -> c[1]++;
                case HALF_DAY -> c[2]++;
                case PAID_LEAVE -> c[3]++;
                case UNPAID_LEAVE -> c[4]++;
                case HOLIDAY -> c[5]++;
                case WEEKLY_OFF -> c[6]++;
            }
            c[7] += r.getWorkedMinutes();
        }

        List<Map<String, Object>> out = new ArrayList<>();
        agg.forEach((dept, c) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("departmentName", dept);
            m.put("presentDays", c[0]);
            m.put("absentDays", c[1]);
            m.put("halfDays", c[2]);
            m.put("paidLeaveDays", c[3]);
            m.put("unpaidLeaveDays", c[4]);
            m.put("holidayDays", c[5]);
            m.put("weeklyOffDays", c[6]);
            m.put("totalWorkedMinutes", c[7]);
            out.add(m);
        });
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> absenceAndHalfDayReport(UUID orgId, LocalDate startDate, LocalDate endDate, UUID departmentId) {
        return filterRecords(orgId, startDate, endDate, departmentId,
                r -> r.getStatus() == AttendanceStatus.ABSENT || r.getStatus() == AttendanceStatus.HALF_DAY);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> lateAndEarlyReport(UUID orgId, LocalDate startDate, LocalDate endDate, UUID departmentId) {
        return filterRecords(orgId, startDate, endDate, departmentId,
                r -> r.getLateMinutes() > 0 || r.getEarlyDepartureMinutes() > 0);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> missingPunchReport(UUID orgId, LocalDate startDate, LocalDate endDate, UUID departmentId) {
        return filterRecords(orgId, startDate, endDate, departmentId,
                r -> (r.getStatus() == AttendanceStatus.PRESENT || r.getStatus() == AttendanceStatus.HALF_DAY)
                        && (r.getCheckInAt() == null || r.getCheckOutAt() == null));
    }

    private List<Map<String, Object>> filterRecords(UUID orgId, LocalDate startDate, LocalDate endDate,
                                                    UUID departmentId, java.util.function.Predicate<AttendanceRecord> pred) {
        Map<UUID, Employee> empMap = employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(orgId).stream()
                .filter(e -> departmentId == null || departmentId.equals(e.getDepartmentId()))
                .collect(Collectors.toMap(Employee::getId, e -> e));
        Map<UUID, String> deptNames = departmentRepository.findByOrganizationIdOrderByNameAsc(orgId).stream()
                .collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));

        return attendanceRepository
                .findByOrganizationIdAndAttendanceDateBetweenOrderByAttendanceDateAscEmployeeIdAsc(orgId, startDate, endDate)
                .stream()
                .filter(r -> empMap.containsKey(r.getEmployeeId()) && pred.test(r))
                .map(r -> {
                    Employee e = empMap.get(r.getEmployeeId());
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", r.getId());
                    m.put("employeeCode", e.getEmployeeCode());
                    m.put("employeeName", e.getFirstName() + " " + e.getLastName());
                    m.put("departmentName", e.getDepartmentId() != null ? deptNames.get(e.getDepartmentId()) : "");
                    m.put("attendanceDate", r.getAttendanceDate());
                    m.put("status", r.getStatus());
                    m.put("checkInAt", r.getCheckInAt());
                    m.put("checkOutAt", r.getCheckOutAt());
                    m.put("workedMinutes", r.getWorkedMinutes());
                    m.put("lateMinutes", r.getLateMinutes());
                    m.put("earlyDepartureMinutes", r.getEarlyDepartureMinutes());
                    m.put("source", r.getSource());
                    return m;
                })
                .toList();
    }

    public byte[] exportCsv(List<Map<String, Object>> rows) {
        if (rows.isEmpty()) {
            return "No records\n".getBytes(StandardCharsets.UTF_8);
        }
        List<String> headers = new ArrayList<>(rows.get(0).keySet());
        StringBuilder sb = new StringBuilder();
        sb.append(headers.stream().map(AttendanceReportService::csvCell).collect(Collectors.joining(","))).append("\n");
        for (Map<String, Object> row : rows) {
            sb.append(headers.stream().map(h -> csvCell(row.get(h))).collect(Collectors.joining(","))).append("\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportXlsx(String sheetName, List<Map<String, Object>> rows) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(sheetName);
            if (!rows.isEmpty()) {
                List<String> headers = new ArrayList<>(rows.get(0).keySet());
                Row hr = sheet.createRow(0);
                for (int i = 0; i < headers.size(); i++) {
                    hr.createCell(i).setCellValue(sanitizeFormula(headers.get(i)));
                }
                for (int r = 0; r < rows.size(); r++) {
                    Row dr = sheet.createRow(r + 1);
                    Map<String, Object> map = rows.get(r);
                    for (int c = 0; c < headers.size(); c++) {
                        Object val = map.get(headers.get(c));
                        dr.createCell(c).setCellValue(sanitizeFormula(val == null ? "" : String.valueOf(val)));
                    }
                }
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate XLSX export", e);
        }
    }

    public static String sanitizeFormula(String s) {
        if (s == null || s.isEmpty()) return "";
        char first = s.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + s;
        }
        return s;
    }

    private static String csvCell(Object val) {
        String s = sanitizeFormula(val == null ? "" : String.valueOf(val));
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
