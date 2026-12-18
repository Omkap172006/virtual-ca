package com.virtualca.service.hr;

import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.*;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class AttendanceImportService {

    public static final String CSV_TEMPLATE =
            "employee_code,attendance_date,status,shift_code,check_in_at,check_out_at,remarks\n"
                    + "EMP001,2026-07-06,PRESENT,GEN,2026-07-06T09:30:00+05:30,2026-07-06T18:30:00+05:30,Sample row\n";

    private final AttendanceImportBatchRepository batchRepository;
    private final AttendanceImportRowRepository rowRepository;
    private final AttendanceRecordRepository attendanceRepository;
    private final EmployeeRepository employeeRepository;
    private final WorkShiftRepository workShiftRepository;
    private final EmployeeShiftAssignmentService shiftAssignmentService;
    private final AttendanceCalculator calculator;
    private final AuditLogService auditLogService;

    public AttendanceImportService(AttendanceImportBatchRepository batchRepository,
                                   AttendanceImportRowRepository rowRepository,
                                   AttendanceRecordRepository attendanceRepository,
                                   EmployeeRepository employeeRepository,
                                   WorkShiftRepository workShiftRepository,
                                   EmployeeShiftAssignmentService shiftAssignmentService,
                                   AttendanceCalculator calculator,
                                   AuditLogService auditLogService) {
        this.batchRepository = batchRepository;
        this.rowRepository = rowRepository;
        this.attendanceRepository = attendanceRepository;
        this.employeeRepository = employeeRepository;
        this.workShiftRepository = workShiftRepository;
        this.shiftAssignmentService = shiftAssignmentService;
        this.calculator = calculator;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> previewCsv(UUID orgId, String fileName, String csvContent) {
        return processCsv(orgId, fileName, csvContent, false, null, null);
    }

    @Transactional
    public Map<String, Object> importCsv(UUID orgId, String fileName, String csvContent, UUID actorId, String actorEmail) {
        return processCsv(orgId, fileName, csvContent, true, actorId, actorEmail);
    }

    private Map<String, Object> processCsv(UUID orgId, String fileName, String csvContent,
                                           boolean persist, UUID actorId, String actorEmail) {
        if (csvContent == null || csvContent.isBlank()) {
            throw new IllegalArgumentException("CSV content is empty");
        }
        String safeFileName = (fileName != null && !fileName.isBlank()) ? fileName.trim() : "attendance.csv";
        String fileHash = sha256(csvContent.trim());

        boolean duplicateBatch = batchRepository.existsByOrganizationIdAndFileHashAndStatus(orgId, fileHash, "COMPLETED");

        Map<String, Employee> empByCode = new HashMap<>();
        for (Employee e : employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(orgId)) {
            empByCode.put(e.getEmployeeCode().trim().toUpperCase(), e);
        }
        Map<String, WorkShift> shiftByCode = new HashMap<>();
        for (WorkShift s : workShiftRepository.findByOrganizationIdOrderByCodeAsc(orgId)) {
            shiftByCode.put(s.getCode().trim().toUpperCase(), s);
        }

        String[] lines = csvContent.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        if (lines.length < 2) {
            throw new IllegalArgumentException("CSV must contain a header row and at least one data row");
        }

        AttendanceImportBatch batch = null;
        if (persist) {
            batch = new AttendanceImportBatch();
            batch.setOrganizationId(orgId);
            batch.setFileName(safeFileName);
            batch.setFileHash(fileHash);
            batch.setStatus("COMPLETED");
            batch.setImportedBy(actorId);
            batch.setImportedByEmail(actorEmail);
            batch = batchRepository.save(batch);
        }

        Set<String> seenInFile = new HashSet<>();
        int total = 0, accepted = 0, rejected = 0, skipped = 0, duplicate = 0;
        List<Map<String, Object>> rowResults = new ArrayList<>();
        List<AttendanceImportRow> rowEntities = new ArrayList<>();

        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            total++;
            int rowNum = i + 1;
            String[] cols = parseCsvLine(line);

            String empCode = col(cols, 0);
            String dateRaw = col(cols, 1);
            String statusRaw = col(cols, 2);
            String shiftCodeRaw = col(cols, 3);
            String checkInRaw = col(cols, 4);
            String checkOutRaw = col(cols, 5);
            String remarksRaw = col(cols, 6);

            String rowStatus = "ACCEPTED";
            String error = null;
            UUID createdRecordId = null;

            try {
                if (empCode.isEmpty()) throw new IllegalArgumentException("Missing employee_code");
                Employee emp = empByCode.get(empCode.toUpperCase());
                if (emp == null) {
                    throw new IllegalArgumentException("Employee '" + empCode + "' not found in this organization");
                }
                if (dateRaw.isEmpty()) throw new IllegalArgumentException("Missing attendance_date");
                LocalDate date = LocalDate.parse(dateRaw);

                String fileKey = emp.getId() + "|" + date;
                if (!seenInFile.add(fileKey)) {
                    rowStatus = "DUPLICATE";
                    error = "Duplicate row for employee and date within CSV file";
                    duplicate++;
                } else {
                    if (statusRaw.isEmpty()) throw new IllegalArgumentException("Missing status");
                    AttendanceStatus status = AttendanceStatus.valueOf(statusRaw.toUpperCase());

                    WorkShift shift = null;
                    if (!shiftCodeRaw.isEmpty()) {
                        shift = shiftByCode.get(shiftCodeRaw.toUpperCase());
                        if (shift == null) {
                            throw new IllegalArgumentException("Shift '" + shiftCodeRaw + "' not found in this organization");
                        }
                    } else {
                        shift = shiftAssignmentService.resolveEffectiveShift(orgId, emp.getId(), date).orElse(null);
                    }

                    OffsetDateTime checkIn = checkInRaw.isEmpty() ? null : OffsetDateTime.parse(checkInRaw);
                    OffsetDateTime checkOut = checkOutRaw.isEmpty() ? null : OffsetDateTime.parse(checkOutRaw);

                    // Validate and compute server-side minutes (never trust client-supplied minutes)
                    AttendanceCalculator.CalculationResult calc = calculator.calculate(date, checkIn, checkOut, shift, null);

                    Optional<AttendanceRecord> existingOpt = attendanceRepository
                            .findByOrganizationIdAndEmployeeIdAndAttendanceDate(orgId, emp.getId(), date);
                    if (existingOpt.isPresent()) {
                        AttendanceRecord existing = existingOpt.get();
                        if (existing.getSource() == AttendanceSource.MANUAL || existing.getSource() == AttendanceSource.EXTERNAL) {
                            rowStatus = "SKIPPED";
                            error = "Existing " + existing.getSource() + " record preserved; use authorized correction workflow";
                            skipped++;
                        } else {
                            rowStatus = "DUPLICATE";
                            error = "Attendance record already exists for " + empCode + " on " + date;
                            duplicate++;
                        }
                    } else if (persist) {
                        AttendanceRecord rec = new AttendanceRecord();
                        rec.setOrganizationId(orgId);
                        rec.setEmployeeId(emp.getId());
                        rec.setAttendanceDate(date);
                        rec.setShiftId(shift != null ? shift.getId() : null);
                        rec.setStatus(status);
                        rec.setCheckInAt(checkIn);
                        rec.setCheckOutAt(checkOut);
                        rec.setWorkedMinutes(calc.workedMinutes());
                        rec.setLateMinutes(calc.lateMinutes());
                        rec.setEarlyDepartureMinutes(calc.earlyDepartureMinutes());
                        rec.setSource(AttendanceSource.EXTERNAL);
                        rec.setRemarks(remarksRaw.isEmpty() ? "Imported via CSV (" + safeFileName + ")" : remarksRaw);
                        rec.setCreatedBy(actorId);
                        rec.setUpdatedBy(actorId);
                        AttendanceRecord saved = attendanceRepository.save(rec);
                        createdRecordId = saved.getId();
                        accepted++;
                    } else {
                        accepted++;
                    }
                }
            } catch (Exception ex) {
                rowStatus = "REJECTED";
                error = ex.getMessage() != null ? ex.getMessage() : "Invalid row";
                rejected++;
            }

            if (persist) {
                AttendanceImportRow row = new AttendanceImportRow();
                row.setOrganizationId(orgId);
                row.setBatchId(batch.getId());
                row.setRowNumber(rowNum);
                row.setEmployeeCode(empCode);
                row.setAttendanceDateRaw(dateRaw);
                row.setStatusRaw(statusRaw);
                row.setShiftCodeRaw(shiftCodeRaw);
                row.setCheckInRaw(checkInRaw);
                row.setCheckOutRaw(checkOutRaw);
                row.setRemarksRaw(remarksRaw);
                row.setRowStatus(rowStatus);
                row.setErrorMessage(error != null && error.length() > 500 ? error.substring(0, 500) : error);
                row.setAttendanceRecordId(createdRecordId);
                rowEntities.add(row);
            }

            Map<String, Object> rm = new LinkedHashMap<>();
            rm.put("rowNumber", rowNum);
            rm.put("employeeCode", empCode);
            rm.put("attendanceDate", dateRaw);
            rm.put("status", statusRaw);
            rm.put("rowStatus", rowStatus);
            rm.put("errorMessage", error);
            rowResults.add(rm);
        }

        if (persist) {
            batch.setTotalRows(total);
            batch.setAcceptedRows(accepted);
            batch.setRejectedRows(rejected);
            batch.setSkippedRows(skipped);
            batch.setDuplicateRows(duplicate);
            batchRepository.save(batch);
            rowRepository.saveAll(rowEntities);
            auditLogService.logEvent(orgId, actorId, actorEmail, "ATTENDANCE_CSV_IMPORTED",
                    "Imported CSV " + safeFileName + " (total=" + total + ", accepted=" + accepted
                            + ", rejected=" + rejected + ", skipped=" + skipped + ", duplicate=" + duplicate + ")");
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("batchId", batch != null ? batch.getId() : null);
        summary.put("fileName", safeFileName);
        summary.put("fileHash", fileHash);
        summary.put("duplicateFileDetected", duplicateBatch);
        summary.put("preview", !persist);
        summary.put("totalRows", total);
        summary.put("acceptedRows", accepted);
        summary.put("rejectedRows", rejected);
        summary.put("skippedRows", skipped);
        summary.put("duplicateRows", duplicate);
        summary.put("rows", rowResults);
        return summary;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listBatches(UUID orgId) {
        return batchRepository.findByOrganizationIdOrderByCreatedAtDesc(orgId).stream().map(b -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", b.getId());
            m.put("fileName", b.getFileName());
            m.put("fileHash", b.getFileHash());
            m.put("status", b.getStatus());
            m.put("totalRows", b.getTotalRows());
            m.put("acceptedRows", b.getAcceptedRows());
            m.put("rejectedRows", b.getRejectedRows());
            m.put("skippedRows", b.getSkippedRows());
            m.put("duplicateRows", b.getDuplicateRows());
            m.put("importedByEmail", b.getImportedByEmail());
            m.put("createdAt", b.getCreatedAt());
            return m;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listBatchRows(UUID orgId, UUID batchId, String rowStatus) {
        batchRepository.findByIdAndOrganizationId(batchId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Import batch not found"));
        List<AttendanceImportRow> rows = (rowStatus != null && !rowStatus.isBlank())
                ? rowRepository.findByOrganizationIdAndBatchIdAndRowStatusOrderByRowNumberAsc(orgId, batchId, rowStatus.toUpperCase())
                : rowRepository.findByOrganizationIdAndBatchIdOrderByRowNumberAsc(orgId, batchId);
        return rows.stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("rowNumber", r.getRowNumber());
            m.put("employeeCode", r.getEmployeeCode());
            m.put("attendanceDate", r.getAttendanceDateRaw());
            m.put("status", r.getStatusRaw());
            m.put("shiftCode", r.getShiftCodeRaw());
            m.put("rowStatus", r.getRowStatus());
            m.put("errorMessage", r.getErrorMessage());
            m.put("attendanceRecordId", r.getAttendanceRecordId());
            return m;
        }).toList();
    }

    private static String col(String[] cols, int idx) {
        return idx < cols.length ? cols[idx].trim() : "";
    }

    private static String[] parseCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                out.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        out.add(sb.toString());
        return out.toArray(new String[0]);
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
