package com.virtualca.service.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.hr.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.hr.PayrollCalculationEngine.AssignmentWithLines;
import com.virtualca.service.hr.PayrollCalculationEngine.CalculatedEmployeeResult;
import com.virtualca.service.hr.PayrollCalculationEngine.EligibilityWindow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PayrollRunService {

    private final PayrollRunRepository runRepository;
    private final PayrollPeriodRepository periodRepository;
    private final PayrollRunItemRepository itemRepository;
    private final PayrollRunItemLineRepository itemLineRepository;
    private final EmployeeRepository employeeRepository;
    private final EmployeeSalaryAssignmentRepository assignmentRepository;
    private final EmployeeSalaryAssignmentLineRepository assignmentLineRepository;
    private final OrganizationRepository organizationRepository;
    private final PayrollCalculationEngine calculationEngine;
    private final AuditLogService auditLogService;
    private final PayrollAttendanceLopService payrollAttendanceLopService;

    public PayrollRunService(PayrollRunRepository runRepository,
                             PayrollPeriodRepository periodRepository,
                             PayrollRunItemRepository itemRepository,
                             PayrollRunItemLineRepository itemLineRepository,
                             EmployeeRepository employeeRepository,
                             EmployeeSalaryAssignmentRepository assignmentRepository,
                             EmployeeSalaryAssignmentLineRepository assignmentLineRepository,
                             OrganizationRepository organizationRepository,
                             PayrollCalculationEngine calculationEngine,
                             AuditLogService auditLogService,
                             PayrollAttendanceLopService payrollAttendanceLopService) {
        this.runRepository = runRepository;
        this.periodRepository = periodRepository;
        this.itemRepository = itemRepository;
        this.itemLineRepository = itemLineRepository;
        this.employeeRepository = employeeRepository;
        this.assignmentRepository = assignmentRepository;
        this.assignmentLineRepository = assignmentLineRepository;
        this.organizationRepository = organizationRepository;
        this.calculationEngine = calculationEngine;
        this.auditLogService = auditLogService;
        this.payrollAttendanceLopService = payrollAttendanceLopService;
    }

    @Transactional(readOnly = true)
    public List<PayrollRunResponse> listRuns(UUID organizationId) {
        ensureActiveOrg(organizationId);
        Map<UUID, PayrollPeriod> periods = periodRepository.findByOrganizationIdOrderByPeriodStartDesc(organizationId)
                .stream().collect(Collectors.toMap(PayrollPeriod::getId, p -> p, (a, b) -> a));
        return runRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId)
                .stream().map(r -> toResponse(r, periods.get(r.getPayrollPeriodId()))).toList();
    }

    @Transactional(readOnly = true)
    public PayrollRunResponse getRun(UUID organizationId, UUID runId) {
        ensureActiveOrg(organizationId);
        PayrollRun run = runRepository.findByIdAndOrganizationId(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        PayrollPeriod period = periodRepository.findByIdAndOrganizationId(run.getPayrollPeriodId(), organizationId)
                .orElse(null);
        return toResponse(run, period);
    }

    @Transactional(readOnly = true)
    public List<PayrollRunItemResponse> getRunItems(UUID organizationId, UUID runId) {
        ensureActiveOrg(organizationId);
        runRepository.findByIdAndOrganizationId(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        return itemRepository.findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(organizationId, runId)
                .stream()
                .map(item -> toItemResponse(item, List.of()))
                .toList();
    }

    @Transactional(readOnly = true)
    public PayrollRunItemResponse getRunItemDetails(UUID organizationId, UUID runId, UUID itemId) {
        ensureActiveOrg(organizationId);
        runRepository.findByIdAndOrganizationId(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        PayrollRunItem item = itemRepository.findByIdAndOrganizationIdAndPayrollRunId(itemId, organizationId, runId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run item not found"));
        List<PayrollRunItemLine> lines = itemLineRepository
                .findByOrganizationIdAndPayrollRunItemIdOrderBySegmentStartAscDisplayOrderAsc(organizationId, item.getId());
        return toItemResponse(item, lines);
    }

    @Transactional
    public PayrollRunResponse createRun(UUID organizationId, UUID periodId,
                                        UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        PayrollPeriod period = periodRepository.findByIdAndOrganizationIdForUpdate(periodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));
        if (period.getStatus() != PayrollPeriodStatus.OPEN) {
            throw new IllegalStateException("Cannot create payroll run for a CLOSED payroll period");
        }
        if (runRepository.existsByOrganizationIdAndPayrollPeriodIdAndStatusNot(
                organizationId, periodId, PayrollRunStatus.CANCELLED)) {
            throw new IllegalStateException("An active payroll run already exists for period " + period.getPeriodName());
        }

        int nextRunNo = runRepository.findMaxRunNumber(organizationId, periodId) + 1;
        PayrollRun run = new PayrollRun();
        run.setOrganizationId(organizationId);
        run.setPayrollPeriodId(period.getId());
        run.setRunNumber(nextRunNo);
        run.setStatus(PayrollRunStatus.DRAFT);
        run.setCreatedBy(actorUserId);

        PayrollRun saved = runRepository.save(run);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_RUN_CREATED",
                "Created payroll run #" + saved.getRunNumber() + " for period " + period.getPeriodName());
        return toResponse(saved, period);
    }

    @Transactional
    public PayrollRunResponse calculateRun(UUID organizationId, UUID runId, boolean recalculate,
                                           UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        PayrollRun run = runRepository.findByIdAndOrganizationIdForUpdate(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        PayrollPeriod period = periodRepository.findByIdAndOrganizationIdForUpdate(run.getPayrollPeriodId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));

        if (period.getStatus() != PayrollPeriodStatus.OPEN) {
            throw new IllegalStateException("Cannot calculate payroll for a CLOSED payroll period");
        }
        if (recalculate) {
            if (run.getStatus() != PayrollRunStatus.CALCULATED) {
                throw new IllegalStateException("Only CALCULATED payroll runs can be recalculated (current: " + run.getStatus() + ")");
            }
        } else if (run.getStatus() != PayrollRunStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT payroll runs can be calculated (current: " + run.getStatus() + ")");
        }

        // Replace prior calculation results cleanly (preserve snapshots table rows via upsert)
        itemRepository.deleteByOrganizationIdAndPayrollRunId(organizationId, run.getId());
        itemRepository.flush();

        List<Employee> employees = employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(organizationId);

        int empCount = 0;
        int failedCount = 0;
        BigDecimal sumEarnings = BigDecimal.ZERO;
        BigDecimal sumDeductions = BigDecimal.ZERO;
        BigDecimal sumEmployerContrib = BigDecimal.ZERO;
        BigDecimal sumNet = BigDecimal.ZERO;
        BigDecimal sumTaxable = BigDecimal.ZERO;

        for (Employee emp : employees) {
            Optional<EligibilityWindow> windowOpt = calculationEngine.computeEligibilityWindow(
                    emp, period.getPeriodStart(), period.getPeriodEnd());
            if (windowOpt.isEmpty()) {
                continue;
            }
            EligibilityWindow window = windowOpt.get();
            empCount++;

            List<EmployeeSalaryAssignment> empAssignments = assignmentRepository
                    .findByOrganizationIdAndEmployeeIdAndStatusNot(
                            organizationId, emp.getId(), SalaryAssignmentStatus.CANCELLED);
            List<AssignmentWithLines> withLines = empAssignments.stream()
                    .map(a -> new AssignmentWithLines(
                            a,
                            assignmentLineRepository.findByOrganizationIdAndAssignmentIdOrderByDisplayOrderAsc(
                                    organizationId, a.getId())))
                    .toList();

            CalculatedEmployeeResult calc = calculationEngine.calculateEmployee(emp, window, withLines);

            BigDecimal lopDays = BigDecimal.ZERO;
            BigDecimal lopAmount = BigDecimal.ZERO;
            BigDecimal adjustedNet = calc.netPayable();
            BigDecimal adjustedTaxable = calc.taxableEarnings();
            boolean itemSuccess = calc.success();
            String itemError = calc.errorMessage();
            if (calc.success()) {
                PayrollAttendanceSnapshot snap = payrollAttendanceLopService.calculateAndUpsertSnapshotForItem(
                        organizationId, run, period, emp, calc.totalEarnings(), actorUserId);
                lopDays = snap.getLopDays();
                lopAmount = snap.getLopAmount();
                BigDecimal rawNet = calc.totalEarnings()
                        .subtract(calc.totalDeductions())
                        .subtract(lopAmount);
                if (rawNet.compareTo(BigDecimal.ZERO) < 0) {
                    itemSuccess = false;
                    itemError = "Total deductions (" + calc.totalDeductions() + ") plus LOP (" + lopAmount
                            + ") exceed gross earnings (" + calc.totalEarnings() + ")";
                    adjustedNet = rawNet;
                } else {
                    adjustedNet = rawNet;
                }
                adjustedTaxable = calc.taxableEarnings()
                        .subtract(lopAmount)
                        .max(BigDecimal.ZERO);
            }

            PayrollRunItem item = new PayrollRunItem();
            item.setOrganizationId(organizationId);
            item.setPayrollRunId(run.getId());
            item.setEmployeeId(emp.getId());
            item.setEmployeeCodeSnapshot(emp.getEmployeeCode());
            item.setEmployeeNameSnapshot(buildFullName(emp));
            item.setPrimaryAssignmentId(calc.primaryAssignmentId());
            item.setSalaryStructureId(calc.salaryStructureId());
            item.setStructureCodeSnapshot(calc.structureCode());
            item.setEligibleDays(calc.eligibleDays());
            item.setTotalPeriodDays(calc.totalPeriodDays());
            item.setGrossBeforeLop(calc.totalEarnings());
            item.setLopDays(lopDays);
            item.setLopAmount(lopAmount);
            item.setTotalEarnings(calc.totalEarnings());
            item.setTotalDeductions(calc.totalDeductions());
            item.setTotalEmployerContributions(calc.totalEmployerContributions());
            item.setNetPayable(adjustedNet);
            item.setTaxableEarnings(adjustedTaxable);
            item.setCalculationStatus(itemSuccess ? PayrollItemCalculationStatus.CALCULATED : PayrollItemCalculationStatus.FAILED);
            item.setErrorMessage(itemError);

            PayrollRunItem savedItem = itemRepository.save(item);
            if (!calc.lines().isEmpty()) {
                for (PayrollRunItemLine line : calc.lines()) {
                    line.setPayrollRunItemId(savedItem.getId());
                }
                itemLineRepository.saveAll(calc.lines());
            }

            if (itemSuccess) {
                sumEarnings = sumEarnings.add(calc.totalEarnings());
                sumDeductions = sumDeductions.add(calc.totalDeductions());
                sumEmployerContrib = sumEmployerContrib.add(calc.totalEmployerContributions());
                sumNet = sumNet.add(adjustedNet);
                sumTaxable = sumTaxable.add(adjustedTaxable);
            } else {
                failedCount++;
            }
        }

        run.setStatus(PayrollRunStatus.CALCULATED);
        run.setEmployeeCount(empCount);
        run.setFailedCount(failedCount);
        run.setTotalEarnings(sumEarnings);
        run.setTotalDeductions(sumDeductions);
        run.setTotalEmployerContributions(sumEmployerContrib);
        run.setTotalNetPayable(sumNet);
        run.setTotalTaxableEarnings(sumTaxable);
        run.setRejectionReason(null);
        run.setCalculatedBy(actorUserId);
        run.setCalculatedAt(OffsetDateTime.now());

        PayrollRun saved = runRepository.save(run);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail,
                recalculate ? "HR_PAYROLL_RUN_RECALCULATED" : "HR_PAYROLL_RUN_CALCULATED",
                (recalculate ? "Recalculated" : "Calculated") + " payroll run #" + saved.getRunNumber()
                        + " for " + period.getPeriodName() + " (employees=" + empCount + ", failed=" + failedCount + ")");
        return toResponse(saved, period);
    }

    @Transactional
    public PayrollRunResponse submitRun(UUID organizationId, UUID runId, UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        PayrollRun run = runRepository.findByIdAndOrganizationIdForUpdate(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        PayrollPeriod period = periodRepository.findByIdAndOrganizationIdForUpdate(run.getPayrollPeriodId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));

        if (period.getStatus() != PayrollPeriodStatus.OPEN) {
            throw new IllegalStateException("Cannot submit payroll run for a CLOSED period");
        }
        if (run.getStatus() != PayrollRunStatus.CALCULATED) {
            throw new IllegalStateException("Only CALCULATED payroll runs can be submitted");
        }
        if (run.getEmployeeCount() == 0) {
            throw new IllegalStateException("Cannot submit a payroll run with zero eligible employees");
        }
        if (run.getFailedCount() > 0) {
            throw new IllegalStateException("Cannot submit payroll run while " + run.getFailedCount() + " employee calculation(s) failed");
        }

        run.setStatus(PayrollRunStatus.SUBMITTED);
        run.setSubmittedBy(actorUserId);
        run.setSubmittedAt(OffsetDateTime.now());
        PayrollRun saved = runRepository.save(run);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_RUN_SUBMITTED",
                "Submitted payroll run #" + saved.getRunNumber() + " for approval");
        return toResponse(saved, period);
    }

    @Transactional
    public PayrollRunResponse approveRun(UUID organizationId, UUID runId, UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        PayrollRun run = runRepository.findByIdAndOrganizationIdForUpdate(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        PayrollPeriod period = periodRepository.findByIdAndOrganizationIdForUpdate(run.getPayrollPeriodId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));

        if (period.getStatus() != PayrollPeriodStatus.OPEN) {
            throw new IllegalStateException("Cannot approve payroll run for a CLOSED period");
        }
        if (run.getStatus() != PayrollRunStatus.SUBMITTED) {
            throw new IllegalStateException("Only SUBMITTED payroll runs can be approved");
        }

        run.setStatus(PayrollRunStatus.APPROVED);
        run.setApprovedBy(actorUserId);
        run.setApprovedAt(OffsetDateTime.now());
        PayrollRun saved = runRepository.save(run);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_RUN_APPROVED",
                "Approved payroll run #" + saved.getRunNumber() + " for period " + period.getPeriodName());
        return toResponse(saved, period);
    }

    @Transactional
    public PayrollRunResponse rejectRun(UUID organizationId, UUID runId, String reason,
                                        UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        PayrollRun run = runRepository.findByIdAndOrganizationIdForUpdate(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        PayrollPeriod period = periodRepository.findByIdAndOrganizationId(run.getPayrollPeriodId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));

        if (run.getStatus() != PayrollRunStatus.SUBMITTED && run.getStatus() != PayrollRunStatus.APPROVED) {
            throw new IllegalStateException("Only SUBMITTED or APPROVED payroll runs can be rejected");
        }

        run.setStatus(PayrollRunStatus.CALCULATED);
        run.setRejectionReason(reason.trim());
        run.setApprovedBy(null);
        run.setApprovedAt(null);
        PayrollRun saved = runRepository.save(run);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_RUN_REJECTED",
                "Rejected payroll run #" + saved.getRunNumber() + " (" + reason.trim() + ")");
        return toResponse(saved, period);
    }

    @Transactional
    public PayrollRunResponse finalizeRun(UUID organizationId, UUID runId, UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        PayrollRun run = runRepository.findByIdAndOrganizationIdForUpdate(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        PayrollPeriod period = periodRepository.findByIdAndOrganizationIdForUpdate(run.getPayrollPeriodId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));

        if (period.getStatus() != PayrollPeriodStatus.OPEN) {
            throw new IllegalStateException("Cannot finalize payroll run for a CLOSED period");
        }
        if (run.getStatus() != PayrollRunStatus.APPROVED) {
            throw new IllegalStateException("Only APPROVED payroll runs can be finalized (current: " + run.getStatus() + ")");
        }
        if (run.getFailedCount() > 0 || run.getEmployeeCount() == 0) {
            throw new IllegalStateException("Payroll run is not eligible for finalization");
        }

        // Reconcile run & item totals against persisted component lines before sealing
        List<PayrollRunItem> items = itemRepository
                .findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(organizationId, run.getId());
        if (items.size() != run.getEmployeeCount()) {
            throw new IllegalStateException("Payroll item count mismatch during finalization");
        }

        BigDecimal runEarn = BigDecimal.ZERO;
        BigDecimal runDed = BigDecimal.ZERO;
        BigDecimal runEmp = BigDecimal.ZERO;
        BigDecimal runNet = BigDecimal.ZERO;
        for (PayrollRunItem item : items) {
            if (item.getCalculationStatus() != PayrollItemCalculationStatus.CALCULATED) {
                throw new IllegalStateException("All employee calculations must succeed before finalization");
            }
            List<PayrollRunItemLine> lines = itemLineRepository
                    .findByOrganizationIdAndPayrollRunItemIdOrderBySegmentStartAscDisplayOrderAsc(organizationId, item.getId());
            BigDecimal itemEarn = BigDecimal.ZERO;
            BigDecimal itemDed = BigDecimal.ZERO;
            BigDecimal itemEmp = BigDecimal.ZERO;
            for (PayrollRunItemLine l : lines) {
                switch (l.getCategory()) {
                    case EARNING -> itemEarn = itemEarn.add(l.getCalculatedAmount());
                    case DEDUCTION -> itemDed = itemDed.add(l.getCalculatedAmount());
                    case EMPLOYER_CONTRIBUTION -> itemEmp = itemEmp.add(l.getCalculatedAmount());
                }
            }
            BigDecimal itemLop = item.getLopAmount() != null ? item.getLopAmount() : BigDecimal.ZERO;
            BigDecimal expectedNet = itemEarn.subtract(itemDed).subtract(itemLop);
            if (expectedNet.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalStateException("Total deductions plus LOP exceed gross earnings for employee "
                        + item.getEmployeeCodeSnapshot());
            }
            if (itemEarn.compareTo(item.getTotalEarnings()) != 0
                    || itemDed.compareTo(item.getTotalDeductions()) != 0
                    || itemEmp.compareTo(item.getTotalEmployerContributions()) != 0
                    || expectedNet.compareTo(item.getNetPayable()) != 0) {
                throw new IllegalStateException("Payroll item totals do not reconcile with component lines and LOP deduction");
            }
            runEarn = runEarn.add(itemEarn);
            runDed = runDed.add(itemDed);
            runEmp = runEmp.add(itemEmp);
            runNet = runNet.add(item.getNetPayable());
        }

        if (runEarn.compareTo(run.getTotalEarnings()) != 0
                || runDed.compareTo(run.getTotalDeductions()) != 0
                || runEmp.compareTo(run.getTotalEmployerContributions()) != 0
                || runNet.compareTo(run.getTotalNetPayable()) != 0) {
            throw new IllegalStateException("Payroll run totals do not reconcile with employee items");
        }

        run.setStatus(PayrollRunStatus.FINALIZED);
        run.setFinalizedBy(actorUserId);
        run.setFinalizedAt(OffsetDateTime.now());
        PayrollRun saved = runRepository.save(run);
        payrollAttendanceLopService.lockAttendanceAndSealSnapshots(organizationId, saved, period, actorUserId);
        // Verify every finalized item's applied LOP matches its sealed attendance snapshot exactly
        for (Map<String, Object> snap : payrollAttendanceLopService.listSnapshotsForRun(organizationId, saved.getId())) {
            UUID empId = (UUID) snap.get("employeeId");
            BigDecimal snapLop = (BigDecimal) snap.get("lopAmount");
            PayrollRunItem item = items.stream().filter(i -> i.getEmployeeId().equals(empId)).findFirst().orElse(null);
            if (item != null && item.getLopAmount().compareTo(snapLop) != 0) {
                throw new IllegalStateException("LOP mismatch for employee " + item.getEmployeeCodeSnapshot()
                        + ": payroll item LOP (" + item.getLopAmount()
                        + ") does not match sealed attendance snapshot LOP (" + snapLop + ")");
            }
        }
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_RUN_FINALIZED",
                "Finalized payroll run #" + saved.getRunNumber() + " for period " + period.getPeriodName());
        return toResponse(saved, period);
    }

    @Transactional
    public PayrollRunResponse cancelRun(UUID organizationId, UUID runId, String reason,
                                        UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        PayrollRun run = runRepository.findByIdAndOrganizationIdForUpdate(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        PayrollPeriod period = periodRepository.findByIdAndOrganizationId(run.getPayrollPeriodId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));

        if (run.getStatus() == PayrollRunStatus.FINALIZED) {
            throw new IllegalStateException("Finalized payroll runs cannot be cancelled");
        }
        if (run.getStatus() == PayrollRunStatus.CANCELLED) {
            throw new IllegalStateException("Payroll run is already cancelled");
        }

        run.setStatus(PayrollRunStatus.CANCELLED);
        run.setCancellationReason(reason.trim());
        run.setCancelledBy(actorUserId);
        run.setCancelledAt(OffsetDateTime.now());
        PayrollRun saved = runRepository.save(run);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_RUN_CANCELLED",
                "Cancelled payroll run #" + saved.getRunNumber() + " (" + reason.trim() + ")");
        return toResponse(saved, period);
    }

    private void ensureActiveOrg(UUID organizationId) {
        boolean active = organizationRepository.findById(organizationId)
                .map(Organization::isActive)
                .orElse(false);
        if (!active) {
            throw new ResourceNotFoundException("Organization not found or inactive");
        }
    }

    private static String buildFullName(Employee e) {
        StringBuilder sb = new StringBuilder(e.getFirstName());
        if (e.getMiddleName() != null && !e.getMiddleName().isBlank()) {
            sb.append(' ').append(e.getMiddleName());
        }
        sb.append(' ').append(e.getLastName());
        return sb.toString();
    }

    public static PayrollRunResponse toResponse(PayrollRun r, PayrollPeriod p) {
        PayrollRunResponse dto = new PayrollRunResponse();
        dto.setId(r.getId());
        dto.setOrganizationId(r.getOrganizationId());
        dto.setPayrollPeriodId(r.getPayrollPeriodId());
        if (p != null) {
            dto.setPeriodName(p.getPeriodName());
            dto.setPeriodStart(p.getPeriodStart());
            dto.setPeriodEnd(p.getPeriodEnd());
        }
        dto.setRunNumber(r.getRunNumber());
        dto.setStatus(r.getStatus());
        dto.setEmployeeCount(r.getEmployeeCount());
        dto.setFailedCount(r.getFailedCount());
        dto.setTotalEarnings(r.getTotalEarnings());
        dto.setTotalDeductions(r.getTotalDeductions());
        dto.setTotalEmployerContributions(r.getTotalEmployerContributions());
        dto.setTotalNetPayable(r.getTotalNetPayable());
        dto.setTotalTaxableEarnings(r.getTotalTaxableEarnings());
        dto.setRejectionReason(r.getRejectionReason());
        dto.setCancellationReason(r.getCancellationReason());
        dto.setCreatedBy(r.getCreatedBy());
        dto.setCalculatedBy(r.getCalculatedBy());
        dto.setCalculatedAt(r.getCalculatedAt());
        dto.setSubmittedBy(r.getSubmittedBy());
        dto.setSubmittedAt(r.getSubmittedAt());
        dto.setApprovedBy(r.getApprovedBy());
        dto.setApprovedAt(r.getApprovedAt());
        dto.setFinalizedBy(r.getFinalizedBy());
        dto.setFinalizedAt(r.getFinalizedAt());
        dto.setCancelledBy(r.getCancelledBy());
        dto.setCancelledAt(r.getCancelledAt());
        dto.setCreatedAt(r.getCreatedAt());
        dto.setUpdatedAt(r.getUpdatedAt());
        return dto;
    }

    public static PayrollRunItemResponse toItemResponse(PayrollRunItem item, List<PayrollRunItemLine> lines) {
        PayrollRunItemResponse r = new PayrollRunItemResponse();
        r.setId(item.getId());
        r.setPayrollRunId(item.getPayrollRunId());
        r.setEmployeeId(item.getEmployeeId());
        r.setEmployeeCode(item.getEmployeeCodeSnapshot());
        r.setEmployeeName(item.getEmployeeNameSnapshot());
        r.setPrimaryAssignmentId(item.getPrimaryAssignmentId());
        r.setSalaryStructureId(item.getSalaryStructureId());
        r.setStructureCode(item.getStructureCodeSnapshot());
        r.setEligibleDays(item.getEligibleDays());
        r.setTotalPeriodDays(item.getTotalPeriodDays());
        r.setGrossBeforeLop(item.getGrossBeforeLop());
        r.setLopDays(item.getLopDays());
        r.setLopAmount(item.getLopAmount());
        r.setTotalEarnings(item.getTotalEarnings());
        r.setTotalDeductions(item.getTotalDeductions());
        r.setTotalEmployerContributions(item.getTotalEmployerContributions());
        r.setNetPayable(item.getNetPayable());
        r.setTaxableEarnings(item.getTaxableEarnings());
        r.setCalculationStatus(item.getCalculationStatus());
        r.setErrorMessage(item.getErrorMessage());
        r.setLines(lines.stream().map(l -> {
            PayrollRunItemLineResponse lr = new PayrollRunItemLineResponse();
            lr.setId(l.getId());
            lr.setAssignmentId(l.getAssignmentId());
            lr.setSegmentStart(l.getSegmentStart());
            lr.setSegmentEnd(l.getSegmentEnd());
            lr.setSegmentDays(l.getSegmentDays());
            lr.setSalaryComponentId(l.getSalaryComponentId());
            lr.setComponentCode(l.getComponentCode());
            lr.setComponentName(l.getComponentName());
            lr.setCategory(l.getCategory());
            lr.setCalculationMethod(l.getCalculationMethod());
            lr.setTaxable(l.isTaxable());
            lr.setConfiguredAmount(l.getConfiguredAmount());
            lr.setConfiguredPercentage(l.getConfiguredPercentage());
            lr.setCalculatedAmount(l.getCalculatedAmount());
            lr.setGlAccountId(l.getGlAccountId());
            lr.setDisplayOrder(l.getDisplayOrder());
            return lr;
        }).toList());
        return r;
    }
}
