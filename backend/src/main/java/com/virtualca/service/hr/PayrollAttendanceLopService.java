package com.virtualca.service.hr;

import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.*;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PayrollAttendanceLopService {

    private final PayrollAttendancePolicyRepository policyRepository;
    private final PayrollAttendanceSnapshotRepository snapshotRepository;
    private final PayrollRunRepository runRepository;
    private final PayrollPeriodRepository periodRepository;
    private final PayrollRunItemRepository itemRepository;
    private final EmployeeRepository employeeRepository;
    private final AttendanceRecordRepository attendanceRepository;
    private final LeaveApplicationRepository leaveApplicationRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final PayrollAttendanceLopCalculator lopCalculator;
    private final AuditLogService auditLogService;

    public PayrollAttendanceLopService(PayrollAttendancePolicyRepository policyRepository,
                                       PayrollAttendanceSnapshotRepository snapshotRepository,
                                       PayrollRunRepository runRepository,
                                       PayrollPeriodRepository periodRepository,
                                       PayrollRunItemRepository itemRepository,
                                       EmployeeRepository employeeRepository,
                                       AttendanceRecordRepository attendanceRepository,
                                       LeaveApplicationRepository leaveApplicationRepository,
                                       LeaveTypeRepository leaveTypeRepository,
                                       PayrollAttendanceLopCalculator lopCalculator,
                                       AuditLogService auditLogService) {
        this.policyRepository = policyRepository;
        this.snapshotRepository = snapshotRepository;
        this.runRepository = runRepository;
        this.periodRepository = periodRepository;
        this.itemRepository = itemRepository;
        this.employeeRepository = employeeRepository;
        this.attendanceRepository = attendanceRepository;
        this.leaveApplicationRepository = leaveApplicationRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.lopCalculator = lopCalculator;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public PayrollAttendancePolicy getEffectivePolicy(UUID orgId) {
        return policyRepository.findByOrganizationId(orgId).orElseGet(() -> {
            PayrollAttendancePolicy def = new PayrollAttendancePolicy();
            def.setOrganizationId(orgId);
            def.setEnabled(false); // Safe default: preserves existing payroll behavior until configured
            def.setDeductUnpaidLeave(true);
            def.setDeductAbsent(true);
            def.setHalfDayLopFactor(new BigDecimal("0.50"));
            def.setMissingAttendanceTreatment("IGNORE");
            return def;
        });
    }

    @Transactional
    public Map<String, Object> savePolicy(UUID orgId, Map<String, Object> body, UUID actorId, String actorEmail) {
        PayrollAttendancePolicy policy = policyRepository.findByOrganizationId(orgId).orElseGet(() -> {
            PayrollAttendancePolicy p = new PayrollAttendancePolicy();
            p.setOrganizationId(orgId);
            return p;
        });

        if (body.containsKey("enabled")) policy.setEnabled(Boolean.parseBoolean(String.valueOf(body.get("enabled"))));
        if (body.containsKey("deductUnpaidLeave")) policy.setDeductUnpaidLeave(Boolean.parseBoolean(String.valueOf(body.get("deductUnpaidLeave"))));
        if (body.containsKey("deductAbsent")) policy.setDeductAbsent(Boolean.parseBoolean(String.valueOf(body.get("deductAbsent"))));
        if (body.containsKey("halfDayLopFactor")) {
            BigDecimal factor = new BigDecimal(String.valueOf(body.get("halfDayLopFactor")));
            if (factor.compareTo(BigDecimal.ZERO) < 0 || factor.compareTo(BigDecimal.ONE) > 0) {
                throw new IllegalArgumentException("halfDayLopFactor must be between 0.00 and 1.00");
            }
            policy.setHalfDayLopFactor(factor);
        }
        if (body.containsKey("missingAttendanceTreatment")) {
            String treatment = String.valueOf(body.get("missingAttendanceTreatment")).toUpperCase();
            if (!List.of("IGNORE", "WARN_ONLY", "TREAT_AS_ABSENT").contains(treatment)) {
                throw new IllegalArgumentException("Invalid missingAttendanceTreatment: " + treatment);
            }
            policy.setMissingAttendanceTreatment(treatment);
        }
        policy.setUpdatedBy(actorId);
        PayrollAttendancePolicy saved = policyRepository.save(policy);
        auditLogService.logEvent(orgId, actorId, actorEmail, "PAYROLL_ATTENDANCE_POLICY_UPDATED",
                "Updated payroll attendance policy (enabled=" + saved.isEnabled()
                        + ", halfDayFactor=" + saved.getHalfDayLopFactor()
                        + ", missing=" + saved.getMissingAttendanceTreatment() + ")");
        return policyToDto(saved);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> previewForEmployee(UUID orgId, UUID periodId, UUID employeeId, BigDecimal grossOverride) {
        PayrollPeriod period = periodRepository.findByIdAndOrganizationId(periodId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));
        Employee emp = employeeRepository.findByIdAndOrganizationId(employeeId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        PayrollAttendancePolicy policy = getEffectivePolicy(orgId);

        LocalDate rangeStart = (emp.getJoiningDate() != null && emp.getJoiningDate().isAfter(period.getPeriodStart()))
                ? emp.getJoiningDate() : period.getPeriodStart();
        LocalDate rangeEnd = (emp.getExitDate() != null && emp.getExitDate().isBefore(period.getPeriodEnd()))
                ? emp.getExitDate() : period.getPeriodEnd();
        int totalPeriodDays = (int) (ChronoUnit.DAYS.between(period.getPeriodStart(), period.getPeriodEnd()) + 1);

        List<AttendanceRecord> att = attendanceRepository
                .findByOrganizationIdAndEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(orgId, employeeId, rangeStart, rangeEnd);
        List<LeaveApplication> leaves = leaveApplicationRepository
                .findByOrganizationIdAndEmployeeIdOrderByStartDateDescCreatedAtDesc(orgId, employeeId);
        Map<UUID, LeaveType> leaveTypeMap = leaveTypeRepository.findByOrganizationIdOrderByCodeAsc(orgId).stream()
                .collect(Collectors.toMap(LeaveType::getId, lt -> lt));

        PayrollAttendanceLopCalculator.LopCalculation calc = lopCalculator.calculate(
                rangeStart, rangeEnd, totalPeriodDays, grossOverride != null ? grossOverride : BigDecimal.ZERO,
                policy, att, leaves, leaveTypeMap);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("employeeId", emp.getId());
        m.put("employeeCode", emp.getEmployeeCode());
        m.put("employeeName", emp.getFirstName() + " " + emp.getLastName());
        m.put("periodId", period.getId());
        m.put("rangeStart", calc.rangeStart());
        m.put("rangeEnd", calc.rangeEnd());
        m.put("totalPeriodDays", calc.totalPeriodDays());
        m.put("eligibleDays", calc.eligibleDays());
        m.put("presentDays", calc.presentDays());
        m.put("absentDays", calc.absentDays());
        m.put("paidLeaveDays", calc.paidLeaveDays());
        m.put("unpaidLeaveDays", calc.unpaidLeaveDays());
        m.put("halfDays", calc.halfDays());
        m.put("holidayDays", calc.holidayDays());
        m.put("weeklyOffDays", calc.weeklyOffDays());
        m.put("missingDays", calc.missingDays());
        m.put("lopDays", calc.lopDays());
        m.put("grossBeforeLop", calc.grossBeforeLop());
        m.put("lopAmount", calc.lopAmount());
        m.put("grossAfterLop", calc.grossAfterLop());
        m.put("policyEnabled", policy.isEnabled());
        m.put("warnings", calc.warnings());
        return m;
    }

    /**
     * Calculates and persists (or updates) a mutable attendance snapshot for a single employee
     * inside an ongoing DRAFT/CALCULATED payroll run calculation transaction.
     */
    @Transactional
    public PayrollAttendanceSnapshot calculateAndUpsertSnapshotForItem(UUID orgId,
                                                                       PayrollRun run,
                                                                       PayrollPeriod period,
                                                                       Employee emp,
                                                                       BigDecimal grossBeforeLop,
                                                                       UUID actorId) {
        PayrollAttendancePolicy policy = getEffectivePolicy(orgId);
        Map<UUID, LeaveType> leaveTypeMap = leaveTypeRepository.findByOrganizationIdOrderByCodeAsc(orgId).stream()
                .collect(Collectors.toMap(LeaveType::getId, lt -> lt));
        int totalPeriodDays = (int) (ChronoUnit.DAYS.between(period.getPeriodStart(), period.getPeriodEnd()) + 1);

        PayrollAttendanceSnapshot snap = snapshotRepository
                .findByOrgRunEmployeeForUpdate(orgId, run.getId(), emp.getId())
                .orElseGet(() -> {
                    PayrollAttendanceSnapshot s = new PayrollAttendanceSnapshot();
                    s.setOrganizationId(orgId);
                    s.setPayrollRunId(run.getId());
                    s.setEmployeeId(emp.getId());
                    s.setPayrollPeriodId(period.getId());
                    return s;
                });

        if (snap.isLocked()) {
            throw new IllegalStateException("Attendance snapshot is already locked and immutable for employee " + emp.getEmployeeCode());
        }

        LocalDate rangeStart = (emp.getJoiningDate() != null && emp.getJoiningDate().isAfter(period.getPeriodStart()))
                ? emp.getJoiningDate() : period.getPeriodStart();
        LocalDate rangeEnd = (emp.getExitDate() != null && emp.getExitDate().isBefore(period.getPeriodEnd()))
                ? emp.getExitDate() : period.getPeriodEnd();

        List<AttendanceRecord> att = attendanceRepository
                .findByOrganizationIdAndEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                        orgId, emp.getId(), rangeStart, rangeEnd);
        List<LeaveApplication> leaves = leaveApplicationRepository
                .findByOrganizationIdAndEmployeeIdOrderByStartDateDescCreatedAtDesc(orgId, emp.getId());

        PayrollAttendanceLopCalculator.LopCalculation calc = lopCalculator.calculate(
                rangeStart, rangeEnd, totalPeriodDays, grossBeforeLop,
                policy, att, leaves, leaveTypeMap);

        snap.setRangeStart(calc.rangeStart());
        snap.setRangeEnd(calc.rangeEnd());
        snap.setTotalPeriodDays(calc.totalPeriodDays());
        snap.setEligibleDays(calc.eligibleDays());
        snap.setPresentDays(calc.presentDays());
        snap.setAbsentDays(calc.absentDays());
        snap.setPaidLeaveDays(calc.paidLeaveDays());
        snap.setUnpaidLeaveDays(calc.unpaidLeaveDays());
        snap.setHalfDays(calc.halfDays());
        snap.setHolidayDays(calc.holidayDays());
        snap.setWeeklyOffDays(calc.weeklyOffDays());
        snap.setMissingDays(calc.missingDays());
        snap.setLopDays(calc.lopDays());
        snap.setGrossBeforeLop(calc.grossBeforeLop());
        snap.setLopAmount(calc.lopAmount());
        snap.setGrossAfterLop(calc.grossAfterLop());
        snap.setPolicyEnabled(policy.isEnabled());
        snap.setPolicyVersion(policy.getVersion());
        snap.setMissingTreatment(policy.getMissingAttendanceTreatment());
        snap.setHalfDayFactor(policy.getHalfDayLopFactor());
        String warnStr = String.join("; ", calc.warnings());
        snap.setWarnings(warnStr.length() > 1000 ? warnStr.substring(0, 1000) : warnStr);
        snap.setCalculatedBy(actorId);
        return snapshotRepository.save(snap);
    }

    /**
     * Generates or refreshes mutable attendance snapshots for a non-finalized payroll run.
     * Refuses to overwrite locked (finalized) snapshots.
     */
    @Transactional
    public List<Map<String, Object>> refreshSnapshotsForRun(UUID orgId, UUID runId, UUID actorId, String actorEmail) {
        PayrollRun run = runRepository.findByIdAndOrganizationId(runId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        if (run.getStatus() == PayrollRunStatus.FINALIZED || run.getStatus() == PayrollRunStatus.CANCELLED) {
            throw new IllegalStateException("Cannot regenerate attendance snapshots for a " + run.getStatus() + " payroll run");
        }
        PayrollPeriod period = periodRepository.findByIdAndOrganizationId(run.getPayrollPeriodId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));
        PayrollAttendancePolicy policy = getEffectivePolicy(orgId);
        Map<UUID, LeaveType> leaveTypeMap = leaveTypeRepository.findByOrganizationIdOrderByCodeAsc(orgId).stream()
                .collect(Collectors.toMap(LeaveType::getId, lt -> lt));
        int totalPeriodDays = (int) (ChronoUnit.DAYS.between(period.getPeriodStart(), period.getPeriodEnd()) + 1);

        List<PayrollRunItem> items = itemRepository
                .findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(orgId, runId);
        List<Map<String, Object>> results = new ArrayList<>();

        for (PayrollRunItem item : items) {
            Employee emp = employeeRepository.findByIdAndOrganizationId(item.getEmployeeId(), orgId).orElse(null);
            if (emp == null) continue;

            PayrollAttendanceSnapshot snap = snapshotRepository
                    .findByOrgRunEmployeeForUpdate(orgId, runId, emp.getId())
                    .orElseGet(() -> {
                        PayrollAttendanceSnapshot s = new PayrollAttendanceSnapshot();
                        s.setOrganizationId(orgId);
                        s.setPayrollRunId(runId);
                        s.setEmployeeId(emp.getId());
                        s.setPayrollPeriodId(period.getId());
                        return s;
                    });

            if (snap.isLocked()) {
                throw new IllegalStateException("Attendance snapshot is already locked and immutable for employee " + emp.getEmployeeCode());
            }

            LocalDate rangeStart = (emp.getJoiningDate() != null && emp.getJoiningDate().isAfter(period.getPeriodStart()))
                    ? emp.getJoiningDate() : period.getPeriodStart();
            LocalDate rangeEnd = (emp.getExitDate() != null && emp.getExitDate().isBefore(period.getPeriodEnd()))
                    ? emp.getExitDate() : period.getPeriodEnd();

            List<AttendanceRecord> att = attendanceRepository
                    .findByOrganizationIdAndEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                            orgId, emp.getId(), rangeStart, rangeEnd);
            List<LeaveApplication> leaves = leaveApplicationRepository
                    .findByOrganizationIdAndEmployeeIdOrderByStartDateDescCreatedAtDesc(orgId, emp.getId());

            PayrollAttendanceLopCalculator.LopCalculation calc = lopCalculator.calculate(
                    rangeStart, rangeEnd, totalPeriodDays, item.getTotalEarnings(),
                    policy, att, leaves, leaveTypeMap);

            snap.setRangeStart(calc.rangeStart());
            snap.setRangeEnd(calc.rangeEnd());
            snap.setTotalPeriodDays(calc.totalPeriodDays());
            snap.setEligibleDays(calc.eligibleDays());
            snap.setPresentDays(calc.presentDays());
            snap.setAbsentDays(calc.absentDays());
            snap.setPaidLeaveDays(calc.paidLeaveDays());
            snap.setUnpaidLeaveDays(calc.unpaidLeaveDays());
            snap.setHalfDays(calc.halfDays());
            snap.setHolidayDays(calc.holidayDays());
            snap.setWeeklyOffDays(calc.weeklyOffDays());
            snap.setMissingDays(calc.missingDays());
            snap.setLopDays(calc.lopDays());
            snap.setGrossBeforeLop(calc.grossBeforeLop());
            snap.setLopAmount(calc.lopAmount());
            snap.setGrossAfterLop(calc.grossAfterLop());
            snap.setPolicyEnabled(policy.isEnabled());
            snap.setPolicyVersion(policy.getVersion());
            snap.setMissingTreatment(policy.getMissingAttendanceTreatment());
            snap.setHalfDayFactor(policy.getHalfDayLopFactor());
            String warnStr = String.join("; ", calc.warnings());
            snap.setWarnings(warnStr.length() > 1000 ? warnStr.substring(0, 1000) : warnStr);
            snap.setCalculatedBy(actorId);

            PayrollAttendanceSnapshot saved = snapshotRepository.save(snap);
            results.add(snapshotToDto(saved, emp));
        }

        auditLogService.logEvent(orgId, actorId, actorEmail, "PAYROLL_ATTENDANCE_SNAPSHOTS_REFRESHED",
                "Refreshed " + results.size() + " attendance snapshots for payroll run " + runId);
        return results;
    }

    /**
     * Atomically locks all attendance records in the payroll period for employees in the finalized run
     * and seals their attendance snapshots as immutable.
     * Uses PESSIMISTIC_WRITE row locks so concurrent attendance corrections serialize cleanly.
     */
    @Transactional
    public void lockAttendanceAndSealSnapshots(UUID orgId, PayrollRun run, PayrollPeriod period, UUID actorId) {
        OffsetDateTime now = OffsetDateTime.now();
        List<PayrollRunItem> items = itemRepository
                .findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(orgId, run.getId());
        for (PayrollRunItem item : items) {
            // Lock and tag attendance records strictly within [periodStart, periodEnd]
            List<AttendanceRecord> recs = attendanceRepository
                    .findByOrganizationIdAndEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                            orgId, item.getEmployeeId(), period.getPeriodStart(), period.getPeriodEnd());
            for (AttendanceRecord r : recs) {
                AttendanceRecord lockedRec = attendanceRepository.findByIdAndOrganizationIdForUpdate(r.getId(), orgId).orElse(r);
                if (lockedRec.getPayrollRunId() != null && !lockedRec.getPayrollRunId().equals(run.getId())) {
                    throw new IllegalStateException("Attendance record on " + lockedRec.getAttendanceDate()
                            + " is already locked by another payroll run (" + lockedRec.getPayrollRunId() + ")");
                }
                lockedRec.setPayrollRunId(run.getId());
                attendanceRepository.save(lockedRec);
            }

            // Seal snapshot if present, or create a sealed baseline snapshot automatically
            PayrollAttendanceSnapshot snap = snapshotRepository
                    .findByOrgRunEmployeeForUpdate(orgId, run.getId(), item.getEmployeeId())
                    .orElse(null);
            if (snap == null) {
                Employee emp = employeeRepository.findByIdAndOrganizationId(item.getEmployeeId(), orgId).orElse(null);
                if (emp != null) {
                    PayrollAttendancePolicy policy = getEffectivePolicy(orgId);
                    Map<UUID, LeaveType> leaveTypeMap = leaveTypeRepository.findByOrganizationIdOrderByCodeAsc(orgId).stream()
                            .collect(Collectors.toMap(LeaveType::getId, lt -> lt));
                    LocalDate rangeStart = (emp.getJoiningDate() != null && emp.getJoiningDate().isAfter(period.getPeriodStart()))
                            ? emp.getJoiningDate() : period.getPeriodStart();
                    LocalDate rangeEnd = (emp.getExitDate() != null && emp.getExitDate().isBefore(period.getPeriodEnd()))
                            ? emp.getExitDate() : period.getPeriodEnd();
                    int totalPeriodDays = (int) (ChronoUnit.DAYS.between(period.getPeriodStart(), period.getPeriodEnd()) + 1);
                    List<LeaveApplication> leaves = leaveApplicationRepository
                            .findByOrganizationIdAndEmployeeIdOrderByStartDateDescCreatedAtDesc(orgId, emp.getId());
                    PayrollAttendanceLopCalculator.LopCalculation calc = lopCalculator.calculate(
                            rangeStart, rangeEnd, totalPeriodDays, item.getTotalEarnings(), policy, recs, leaves, leaveTypeMap);
                    snap = new PayrollAttendanceSnapshot();
                    snap.setOrganizationId(orgId);
                    snap.setPayrollRunId(run.getId());
                    snap.setEmployeeId(emp.getId());
                    snap.setPayrollPeriodId(period.getId());
                    snap.setRangeStart(calc.rangeStart());
                    snap.setRangeEnd(calc.rangeEnd());
                    snap.setTotalPeriodDays(calc.totalPeriodDays());
                    snap.setEligibleDays(calc.eligibleDays());
                    snap.setPresentDays(calc.presentDays());
                    snap.setAbsentDays(calc.absentDays());
                    snap.setPaidLeaveDays(calc.paidLeaveDays());
                    snap.setUnpaidLeaveDays(calc.unpaidLeaveDays());
                    snap.setHalfDays(calc.halfDays());
                    snap.setHolidayDays(calc.holidayDays());
                    snap.setWeeklyOffDays(calc.weeklyOffDays());
                    snap.setMissingDays(calc.missingDays());
                    snap.setLopDays(calc.lopDays());
                    snap.setGrossBeforeLop(calc.grossBeforeLop());
                    snap.setLopAmount(calc.lopAmount());
                    snap.setGrossAfterLop(calc.grossAfterLop());
                    snap.setPolicyEnabled(policy.isEnabled());
                    snap.setPolicyVersion(policy.getVersion());
                    snap.setMissingTreatment(policy.getMissingAttendanceTreatment());
                    snap.setHalfDayFactor(policy.getHalfDayLopFactor());
                    snap.setCalculatedBy(actorId);
                }
            }
            if (snap != null && !snap.isLocked()) {
                snap.setLocked(true);
                snap.setLockedAt(now);
                snapshotRepository.save(snap);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listSnapshotsForRun(UUID orgId, UUID runId) {
        runRepository.findByIdAndOrganizationId(runId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        return snapshotRepository.findByOrganizationIdAndPayrollRunIdOrderByCreatedAtAsc(orgId, runId).stream()
                .map(s -> snapshotToDto(s, employeeRepository.findByIdAndOrganizationId(s.getEmployeeId(), orgId).orElse(null)))
                .toList();
    }

    public Map<String, Object> policyToDto(PayrollAttendancePolicy p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("organizationId", p.getOrganizationId());
        m.put("enabled", p.isEnabled());
        m.put("deductUnpaidLeave", p.isDeductUnpaidLeave());
        m.put("deductAbsent", p.isDeductAbsent());
        m.put("halfDayLopFactor", p.getHalfDayLopFactor());
        m.put("missingAttendanceTreatment", p.getMissingAttendanceTreatment());
        m.put("version", p.getVersion());
        return m;
    }

    private Map<String, Object> snapshotToDto(PayrollAttendanceSnapshot s, Employee emp) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("payrollRunId", s.getPayrollRunId());
        m.put("employeeId", s.getEmployeeId());
        m.put("employeeCode", emp != null ? emp.getEmployeeCode() : null);
        m.put("employeeName", emp != null ? emp.getFirstName() + " " + emp.getLastName() : null);
        m.put("rangeStart", s.getRangeStart());
        m.put("rangeEnd", s.getRangeEnd());
        m.put("totalPeriodDays", s.getTotalPeriodDays());
        m.put("eligibleDays", s.getEligibleDays());
        m.put("presentDays", s.getPresentDays());
        m.put("absentDays", s.getAbsentDays());
        m.put("paidLeaveDays", s.getPaidLeaveDays());
        m.put("unpaidLeaveDays", s.getUnpaidLeaveDays());
        m.put("halfDays", s.getHalfDays());
        m.put("holidayDays", s.getHolidayDays());
        m.put("weeklyOffDays", s.getWeeklyOffDays());
        m.put("missingDays", s.getMissingDays());
        m.put("lopDays", s.getLopDays());
        m.put("grossBeforeLop", s.getGrossBeforeLop());
        m.put("lopAmount", s.getLopAmount());
        m.put("grossAfterLop", s.getGrossAfterLop());
        m.put("policyEnabled", s.isPolicyEnabled());
        m.put("policyVersion", s.getPolicyVersion());
        m.put("missingTreatment", s.getMissingTreatment());
        m.put("halfDayFactor", s.getHalfDayFactor());
        m.put("warnings", s.getWarnings());
        m.put("locked", s.isLocked());
        m.put("lockedAt", s.getLockedAt());
        return m;
    }
}
