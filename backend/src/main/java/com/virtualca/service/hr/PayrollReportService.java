package com.virtualca.service.hr;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.hr.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.hr.*;
import com.virtualca.repository.AuditLogRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.hr.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PayrollReportService {

    private final PayrollPeriodRepository periodRepository;
    private final PayrollRunRepository runRepository;
    private final PayrollRunItemRepository itemRepository;
    private final PayrollRunItemLineRepository lineRepository;
    private final PayrollAccountingRecordRepository accountingRecordRepository;
    private final PayrollPaymentAllocationRepository allocationRepository;
    private final PayrollTdsCalculationRepository tdsCalculationRepository;
    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final DesignationRepository designationRepository;
    private final EmployeeTaxRegimeSelectionRepository regimeSelectionRepository;
    private final OrganizationRepository organizationRepository;
    private final AuditLogRepository auditLogRepository;

    public PayrollReportService(PayrollPeriodRepository periodRepository,
                                PayrollRunRepository runRepository,
                                PayrollRunItemRepository itemRepository,
                                PayrollRunItemLineRepository lineRepository,
                                PayrollAccountingRecordRepository accountingRecordRepository,
                                PayrollPaymentAllocationRepository allocationRepository,
                                PayrollTdsCalculationRepository tdsCalculationRepository,
                                EmployeeRepository employeeRepository,
                                DepartmentRepository departmentRepository,
                                DesignationRepository designationRepository,
                                EmployeeTaxRegimeSelectionRepository regimeSelectionRepository,
                                OrganizationRepository organizationRepository,
                                AuditLogRepository auditLogRepository) {
        this.periodRepository = periodRepository;
        this.runRepository = runRepository;
        this.itemRepository = itemRepository;
        this.lineRepository = lineRepository;
        this.accountingRecordRepository = accountingRecordRepository;
        this.allocationRepository = allocationRepository;
        this.tdsCalculationRepository = tdsCalculationRepository;
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.designationRepository = designationRepository;
        this.regimeSelectionRepository = regimeSelectionRepository;
        this.organizationRepository = organizationRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(readOnly = true)
    public PayrollReportSummaryResponse getSummary(UUID orgId, String financialYear, LocalDate fromDate, LocalDate toDate) {
        PayrollReportSummaryResponse resp = new PayrollReportSummaryResponse();
        resp.setFinancialYear(financialYear);

        List<PayrollPeriod> periods = periodRepository.findByOrganizationIdOrderByPeriodStartDesc(orgId);
        Map<UUID, PayrollPeriod> periodMap = periods.stream().collect(Collectors.toMap(PayrollPeriod::getId, p -> p));

        List<PayrollRun> allRuns = runRepository.findByOrganizationIdOrderByCreatedAtDesc(orgId);
        List<PayrollRun> filteredRuns = allRuns.stream().filter(r -> {
            PayrollPeriod p = periodMap.get(r.getPayrollPeriodId());
            if (p == null) return false;
            if (fromDate != null && p.getPeriodEnd().isBefore(fromDate)) return false;
            if (toDate != null && p.getPeriodStart().isAfter(toDate)) return false;
            if (financialYear != null && !financialYear.isBlank()) {
                LocalDate[] fyBounds = parseFyBounds(financialYear);
                if (fyBounds != null && (p.getPeriodEnd().isBefore(fyBounds[0]) || p.getPeriodStart().isAfter(fyBounds[1]))) {
                    return false;
                }
            }
            return true;
        }).toList();

        resp.setTotalRuns(filteredRuns.size());
        Set<UUID> runIds = new HashSet<>();
        for (PayrollRun r : filteredRuns) {
            runIds.add(r.getId());
            switch (r.getStatus()) {
                case DRAFT, CALCULATED, SUBMITTED -> resp.setDraftOrCalculatedRuns(resp.getDraftOrCalculatedRuns() + 1);
                case APPROVED -> resp.setApprovedRuns(resp.getApprovedRuns() + 1);
                case FINALIZED -> {
                    resp.setFinalizedRuns(resp.getFinalizedRuns() + 1);
                    resp.setTotalGrossEarnings(resp.getTotalGrossEarnings().add(r.getTotalEarnings()));
                    resp.setTotalEmployeeDeductions(resp.getTotalEmployeeDeductions().add(r.getTotalDeductions()));
                    resp.setTotalEmployerContributions(resp.getTotalEmployerContributions().add(r.getTotalEmployerContributions()));
                    resp.setTotalNetPayable(resp.getTotalNetPayable().add(r.getTotalNetPayable()));
                }
                case CANCELLED -> resp.setCancelledRuns(resp.getCancelledRuns() + 1);
            }
        }

        // Accruals & payments for filtered runs
        for (UUID runId : runIds) {
            accountingRecordRepository.findByOrganizationIdAndPayrollRunId(orgId, runId).ifPresent(acc -> {
                if (acc.getPostingStatus() == PayrollAccountingStatus.POSTED) {
                    resp.setTotalAccruedNetPayable(resp.getTotalAccruedNetPayable().add(acc.getTotalNetSalaryPayable()));
                }
            });
            for (PayrollPaymentAllocation a : allocationRepository.findByOrganizationIdAndPayrollRunIdOrderByPaymentDateDescCreatedAtDesc(orgId, runId)) {
                if (a.getStatus() == PayrollPaymentStatus.POSTED) {
                    resp.setTotalPostedPayments(resp.getTotalPostedPayments().add(a.getPaymentAmount()));
                } else if (a.getStatus() == PayrollPaymentStatus.REVERSED) {
                    resp.setTotalReversedPayments(resp.getTotalReversedPayments().add(a.getPaymentAmount()));
                }
            }
            for (PayrollRunItem item : itemRepository.findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(orgId, runId)) {
                if (item.getCalculationStatus() == PayrollItemCalculationStatus.CALCULATED) {
                    resp.setTotalActualTdsDeducted(resp.getTotalActualTdsDeducted().add(computeItemTds(orgId, item.getId())));
                }
            }
        }
        resp.setOutstandingSalaryPayable(resp.getTotalAccruedNetPayable().subtract(resp.getTotalPostedPayments()).max(BigDecimal.ZERO));

        // Employee & regime stats (excluding sensitive fields)
        List<Employee> emps = employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(orgId);
        long activeCount = 0;
        long joinings = 0;
        long exits = 0;
        Map<String, Long> regimeDist = new LinkedHashMap<>();
        regimeDist.put("OLD_REGIME", 0L);
        regimeDist.put("NEW_REGIME", 0L);
        BigDecimal estAnnualTds = BigDecimal.ZERO;

        for (Employee e : emps) {
            if (e.getEmploymentStatus() == EmploymentStatus.ACTIVE) activeCount++;
            if (e.getJoiningDate() != null
                    && (fromDate == null || !e.getJoiningDate().isBefore(fromDate))
                    && (toDate == null || !e.getJoiningDate().isAfter(toDate))) {
                joinings++;
            }
            if (e.getExitDate() != null
                    && (fromDate == null || !e.getExitDate().isBefore(fromDate))
                    && (toDate == null || !e.getExitDate().isAfter(toDate))) {
                exits++;
            }
            if (financialYear != null && !financialYear.isBlank()) {
                regimeSelectionRepository.findByOrganizationIdAndEmployeeIdAndFinancialYearAndStatus(
                        orgId, e.getId(), financialYear.trim(), TaxRegimeSelectionStatus.ACTIVE)
                        .ifPresent(sel -> regimeDist.merge(sel.getRegime().name(), 1L, Long::sum));
                List<PayrollTdsCalculation> calcs = tdsCalculationRepository
                        .findByOrganizationIdAndEmployeeIdAndFinancialYearOrderByCalculatedAtDesc(orgId, e.getId(), financialYear.trim());
                if (!calcs.isEmpty()) {
                    estAnnualTds = estAnnualTds.add(calcs.get(0).getAnnualEstimatedTax());
                }
            }
        }
        resp.setActiveEmployees(activeCount);
        resp.setJoiningsInPeriod(joinings);
        resp.setExitsInPeriod(exits);
        resp.setRegimeDistribution(regimeDist);
        resp.setTotalEstimatedAnnualTds(estAnnualTds);
        return resp;
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<PayrollRegisterRowResponse> getRegister(UUID orgId, UUID runId, int page, int size) {
        PayrollRun run = runRepository.findByIdAndOrganizationId(runId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)));
        Page<PayrollRunItem> itemPage = itemRepository.findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(orgId, runId, pageable);

        Map<UUID, Employee> empMap = employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(orgId)
                .stream().collect(Collectors.toMap(Employee::getId, e -> e));
        Map<UUID, String> deptNames = departmentRepository.findByOrganizationIdOrderByNameAsc(orgId)
                .stream().collect(Collectors.toMap(Department::getId, Department::getName));
        Map<UUID, String> desigNames = designationRepository.findByOrganizationIdOrderByNameAsc(orgId)
                .stream().collect(Collectors.toMap(Designation::getId, Designation::getName));

        List<PayrollRegisterRowResponse> rows = itemPage.getContent().stream().map(item -> {
            Employee emp = empMap.get(item.getEmployeeId());
            PayrollRegisterRowResponse r = new PayrollRegisterRowResponse();
            r.setPayrollRunItemId(item.getId());
            r.setPayrollRunId(runId);
            r.setEmployeeId(item.getEmployeeId());
            r.setEmployeeCode(item.getEmployeeCodeSnapshot());
            r.setEmployeeName(item.getEmployeeNameSnapshot());
            r.setDepartmentName(emp != null && emp.getDepartmentId() != null ? deptNames.get(emp.getDepartmentId()) : null);
            r.setDesignationName(emp != null && emp.getDesignationId() != null ? desigNames.get(emp.getDesignationId()) : null);
            r.setStructureCode(item.getStructureCodeSnapshot());
            r.setEligibleDays(item.getEligibleDays());
            r.setTotalPeriodDays(item.getTotalPeriodDays());
            r.setTotalEarnings(item.getTotalEarnings());
            r.setTotalDeductions(item.getTotalDeductions());
            r.setEmployerContributions(item.getTotalEmployerContributions());
            r.setNetPayable(item.getNetPayable());
            r.setActualTdsDeducted(computeItemTds(orgId, item.getId()));
            r.setCalculationStatus(item.getCalculationStatus());
            r.setRunStatus(run.getStatus());
            return r;
        }).toList();

        return new PaginatedResponse<>(rows, itemPage.getNumber(), itemPage.getSize(),
                itemPage.getTotalElements(), itemPage.getTotalPages(), itemPage.isLast());
    }

    @Transactional(readOnly = true)
    public List<PayrollGroupSummaryRow> getDepartmentSummary(UUID orgId, UUID runId) {
        return groupSummary(orgId, runId, true);
    }

    @Transactional(readOnly = true)
    public List<PayrollGroupSummaryRow> getDesignationSummary(UUID orgId, UUID runId) {
        return groupSummary(orgId, runId, false);
    }

    @Transactional(readOnly = true)
    public List<PayrollComponentSummaryRow> getComponentBreakdown(UUID orgId, UUID runId) {
        runRepository.findByIdAndOrganizationId(runId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        List<PayrollRunItem> items = itemRepository.findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(orgId, runId);
        Map<String, PayrollComponentSummaryRow> grouped = new LinkedHashMap<>();
        for (PayrollRunItem item : items) {
            if (item.getCalculationStatus() != PayrollItemCalculationStatus.CALCULATED) continue;
            for (PayrollRunItemLine line : lineRepository.findByOrganizationIdAndPayrollRunItemIdOrderBySegmentStartAscDisplayOrderAsc(orgId, item.getId())) {
                String key = line.getCategory().name() + ":" + line.getComponentCode();
                PayrollComponentSummaryRow row = grouped.computeIfAbsent(key, k -> {
                    PayrollComponentSummaryRow c = new PayrollComponentSummaryRow();
                    c.setComponentCode(line.getComponentCode());
                    c.setComponentName(line.getComponentName());
                    c.setCategory(line.getCategory());
                    return c;
                });
                row.setTotalAmount(row.getTotalAmount().add(line.getCalculatedAmount()));
            }
        }
        return new ArrayList<>(grouped.values());
    }

    @Transactional(readOnly = true)
    public List<PayrollTdsReportRow> getTdsReport(UUID orgId, String financialYear, UUID runId) {
        List<Employee> emps = employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(orgId);
        Map<UUID, BigDecimal> runTdsByEmp = new HashMap<>();
        if (runId != null) {
            for (PayrollRunItem item : itemRepository.findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(orgId, runId)) {
                runTdsByEmp.put(item.getEmployeeId(), computeItemTds(orgId, item.getId()));
            }
        }

        List<PayrollTdsReportRow> out = new ArrayList<>();
        for (Employee emp : emps) {
            List<PayrollTdsCalculation> calcs = tdsCalculationRepository
                    .findByOrganizationIdAndEmployeeIdAndFinancialYearOrderByCalculatedAtDesc(orgId, emp.getId(), financialYear.trim());
            BigDecimal actualRunTds = runTdsByEmp.getOrDefault(emp.getId(), BigDecimal.ZERO);
            if (calcs.isEmpty() && actualRunTds.compareTo(BigDecimal.ZERO) == 0) {
                continue;
            }
            PayrollTdsReportRow row = new PayrollTdsReportRow();
            row.setEmployeeId(emp.getId());
            row.setEmployeeCode(emp.getEmployeeCode());
            row.setEmployeeName(emp.getFirstName() + " " + emp.getLastName());
            row.setFinancialYear(financialYear.trim());
            row.setActualRunTdsDeducted(actualRunTds);
            if (!calcs.isEmpty()) {
                PayrollTdsCalculation latest = calcs.get(0);
                row.setRegime(latest.getRegime());
                row.setProjectedAnnualGross(latest.getProjectedAnnualGross());
                row.setTaxableIncome(latest.getTaxableIncome());
                row.setAnnualEstimatedTax(latest.getAnnualEstimatedTax());
                row.setTdsAlreadyDeducted(latest.getTdsAlreadyDeducted());
                row.setSuggestedMonthlyTds(latest.getSuggestedMonthlyTds());
                row.setRemainingEstimatedTax(latest.getRemainingEstimatedTax());
            }
            out.add(row);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<EmployeeJoiningExitRow> getJoiningsExits(UUID orgId, LocalDate fromDate, LocalDate toDate) {
        Map<UUID, String> deptNames = departmentRepository.findByOrganizationIdOrderByNameAsc(orgId)
                .stream().collect(Collectors.toMap(Department::getId, Department::getName));
        Map<UUID, String> desigNames = designationRepository.findByOrganizationIdOrderByNameAsc(orgId)
                .stream().collect(Collectors.toMap(Designation::getId, Designation::getName));

        return employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(orgId).stream()
                .filter(e -> {
                    boolean joinMatch = e.getJoiningDate() != null
                            && (fromDate == null || !e.getJoiningDate().isBefore(fromDate))
                            && (toDate == null || !e.getJoiningDate().isAfter(toDate));
                    boolean exitMatch = e.getExitDate() != null
                            && (fromDate == null || !e.getExitDate().isBefore(fromDate))
                            && (toDate == null || !e.getExitDate().isAfter(toDate));
                    return (fromDate == null && toDate == null) || joinMatch || exitMatch;
                })
                .map(e -> {
                    EmployeeJoiningExitRow r = new EmployeeJoiningExitRow();
                    r.setEmployeeId(e.getId());
                    r.setEmployeeCode(e.getEmployeeCode());
                    r.setEmployeeName(e.getFirstName() + " " + e.getLastName());
                    r.setDepartmentName(e.getDepartmentId() != null ? deptNames.get(e.getDepartmentId()) : null);
                    r.setDesignationName(e.getDesignationId() != null ? desigNames.get(e.getDesignationId()) : null);
                    r.setJoiningDate(e.getJoiningDate());
                    r.setExitDate(e.getExitDate());
                    r.setEmploymentStatus(e.getEmploymentStatus());
                    r.setEmploymentType(e.getEmploymentType());
                    return r;
                }).toList();
    }

    @Transactional(readOnly = true)
    public EmployeeSalaryStatementResponse getSalaryStatement(UUID orgId, UUID runId, UUID employeeId) {
        PayrollRun run = runRepository.findByIdAndOrganizationId(runId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        if (run.getStatus() != PayrollRunStatus.FINALIZED) {
            throw new IllegalStateException("Official salary statements can only be generated for FINALIZED payroll runs");
        }
        PayrollPeriod period = periodRepository.findByIdAndOrganizationId(run.getPayrollPeriodId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));
        PayrollRunItem item = itemRepository.findByOrganizationIdAndPayrollRunIdAndEmployeeId(orgId, runId, employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee payroll item not found for this run"));
        if (item.getCalculationStatus() != PayrollItemCalculationStatus.CALCULATED) {
            throw new IllegalStateException("Cannot generate salary statement for a failed calculation item");
        }

        Organization org = organizationRepository.findById(orgId).orElse(null);
        Employee emp = employeeRepository.findByIdAndOrganizationId(employeeId, orgId).orElse(null);
        String deptName = (emp != null && emp.getDepartmentId() != null)
                ? departmentRepository.findByIdAndOrganizationId(emp.getDepartmentId(), orgId).map(Department::getName).orElse(null)
                : null;
        String desigName = (emp != null && emp.getDesignationId() != null)
                ? designationRepository.findByIdAndOrganizationId(emp.getDesignationId(), orgId).map(Designation::getName).orElse(null)
                : null;

        List<PayrollRunItemLine> lines = lineRepository
                .findByOrganizationIdAndPayrollRunItemIdOrderBySegmentStartAscDisplayOrderAsc(orgId, item.getId());

        EmployeeSalaryStatementResponse stmt = new EmployeeSalaryStatementResponse();
        stmt.setOrganizationName(org != null ? org.getBusinessName() : "Organization");
        stmt.setOrganizationGstin(org != null ? org.getTaxId() : null);
        stmt.setPayrollRunId(run.getId());
        stmt.setEmployeeId(employeeId);
        stmt.setEmployeeCode(item.getEmployeeCodeSnapshot());
        stmt.setEmployeeName(item.getEmployeeNameSnapshot());
        stmt.setDepartmentName(deptName);
        stmt.setDesignationName(desigName);
        stmt.setPeriodName(period.getPeriodName());
        stmt.setPeriodStart(period.getPeriodStart());
        stmt.setPeriodEnd(period.getPeriodEnd());
        stmt.setEligibleDays(item.getEligibleDays());
        stmt.setTotalPeriodDays(item.getTotalPeriodDays());
        stmt.setRunStatus(run.getStatus());
        stmt.setFinalizedAt(run.getFinalizedAt());
        stmt.setGeneratedAt(OffsetDateTime.now());
        stmt.setGrossEarnings(item.getTotalEarnings());
        stmt.setTotalDeductions(item.getTotalDeductions());
        stmt.setEmployerContributions(item.getTotalEmployerContributions());
        stmt.setNetSalary(item.getNetPayable());

        BigDecimal tdsDeducted = BigDecimal.ZERO;
        for (PayrollRunItemLine l : lines) {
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
            lr.setDisplayOrder(l.getDisplayOrder());

            switch (l.getCategory()) {
                case EARNING -> stmt.getEarningsLines().add(lr);
                case DEDUCTION -> {
                    stmt.getDeductionLines().add(lr);
                    if (isTdsCode(l.getComponentCode())) {
                        tdsDeducted = tdsDeducted.add(l.getCalculatedAmount());
                    }
                }
                case EMPLOYER_CONTRIBUTION -> stmt.getEmployerContributionLines().add(lr);
            }
        }
        stmt.setTdsDeducted(tdsDeducted);
        return stmt;
    }

    @Transactional(readOnly = true)
    public List<PayrollAuditActivityRow> getRecentAuditActivity(UUID orgId) {
        return auditLogRepository.findTop50ByOrganizationIdAndEventTypeStartingWithOrderByCreatedAtDesc(orgId, "HR_")
                .stream()
                .map(a -> {
                    PayrollAuditActivityRow r = new PayrollAuditActivityRow();
                    r.setId(a.getId());
                    r.setEventType(a.getEventType());
                    r.setDescription(a.getDescription());
                    r.setActorEmail(a.getActorEmail());
                    r.setCreatedAt(a.getCreatedAt());
                    return r;
                }).toList();
    }

    private List<PayrollGroupSummaryRow> groupSummary(UUID orgId, UUID runId, boolean byDepartment) {
        runRepository.findByIdAndOrganizationId(runId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        List<PayrollRunItem> items = itemRepository.findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(orgId, runId);
        Map<UUID, Employee> empMap = employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(orgId)
                .stream().collect(Collectors.toMap(Employee::getId, e -> e));
        Map<UUID, Department> depts = departmentRepository.findByOrganizationIdOrderByNameAsc(orgId)
                .stream().collect(Collectors.toMap(Department::getId, d -> d));
        Map<UUID, Designation> desigs = designationRepository.findByOrganizationIdOrderByNameAsc(orgId)
                .stream().collect(Collectors.toMap(Designation::getId, d -> d));

        Map<String, PayrollGroupSummaryRow> grouped = new LinkedHashMap<>();
        for (PayrollRunItem item : items) {
            if (item.getCalculationStatus() != PayrollItemCalculationStatus.CALCULATED) continue;
            Employee emp = empMap.get(item.getEmployeeId());
            UUID grpId = emp != null ? (byDepartment ? emp.getDepartmentId() : emp.getDesignationId()) : null;
            String grpCode = "UNASSIGNED";
            String grpName = "Unassigned";
            if (grpId != null) {
                if (byDepartment && depts.containsKey(grpId)) {
                    grpCode = depts.get(grpId).getCode();
                    grpName = depts.get(grpId).getName();
                } else if (!byDepartment && desigs.containsKey(grpId)) {
                    grpCode = desigs.get(grpId).getCode();
                    grpName = desigs.get(grpId).getName();
                }
            }
            String key = grpId != null ? grpId.toString() : "UNASSIGNED";
            PayrollGroupSummaryRow row = grouped.computeIfAbsent(key, k -> {
                PayrollGroupSummaryRow g = new PayrollGroupSummaryRow();
                g.setGroupId(grpId);
                return g;
            });
            row.setGroupCode(grpCode);
            row.setGroupName(grpName);
            row.setEmployeeCount(row.getEmployeeCount() + 1);
            row.setTotalEarnings(row.getTotalEarnings().add(item.getTotalEarnings()));
            row.setTotalDeductions(row.getTotalDeductions().add(item.getTotalDeductions()));
            row.setTotalEmployerContributions(row.getTotalEmployerContributions().add(item.getTotalEmployerContributions()));
            row.setTotalNetPayable(row.getTotalNetPayable().add(item.getNetPayable()));
        }
        return new ArrayList<>(grouped.values());
    }

    private BigDecimal computeItemTds(UUID orgId, UUID itemId) {
        return lineRepository.findByOrganizationIdAndPayrollRunItemIdOrderBySegmentStartAscDisplayOrderAsc(orgId, itemId)
                .stream()
                .filter(l -> l.getCategory() == SalaryComponentCategory.DEDUCTION && isTdsCode(l.getComponentCode()))
                .map(PayrollRunItemLine::getCalculatedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private boolean isTdsCode(String code) {
        return code != null && (code.equalsIgnoreCase("TDS") || code.toUpperCase().startsWith("TDS_"));
    }

    private LocalDate[] parseFyBounds(String fy) {
        try {
            String trimmed = fy.trim().replace("FY", "").trim();
            int startYear = Integer.parseInt(trimmed.substring(0, 4));
            return new LocalDate[]{LocalDate.of(startYear, 4, 1), LocalDate.of(startYear + 1, 3, 31)};
        } catch (Exception ex) {
            return null;
        }
    }
}
