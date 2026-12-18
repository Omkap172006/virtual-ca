package com.virtualca.service.hr;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.dto.hr.ApplyTdsToRunRequest;
import com.virtualca.dto.hr.PayrollTdsCalculationResponse;
import com.virtualca.dto.hr.PayrollTdsEstimateRequest;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.hr.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class PayrollTdsService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final EmployeeRepository employeeRepository;
    private final EmployeeSalaryAssignmentRepository assignmentRepository;
    private final EmployeeSalaryAssignmentLineRepository assignmentLineRepository;
    private final EmployeeTaxRegimeSelectionRepository regimeSelectionRepository;
    private final EmployeeTaxDeclarationRepository declarationRepository;
    private final PayrollTaxConfigRepository taxConfigRepository;
    private final PayrollTaxSlabRepository taxSlabRepository;
    private final PayrollTaxRuleRepository taxRuleRepository;
    private final PayrollTdsCalculationRepository tdsCalculationRepository;
    private final PayrollPeriodRepository payrollPeriodRepository;
    private final PayrollRunRepository payrollRunRepository;
    private final PayrollRunItemRepository payrollRunItemRepository;
    private final PayrollRunItemLineRepository payrollRunItemLineRepository;
    private final SalaryComponentRepository salaryComponentRepository;
    private final ChartOfAccountRepository accountRepository;
    private final PayrollTdsCalculationEngine engine;
    private final ObjectMapper objectMapper;
    private final AuditLogService auditLogService;

    public PayrollTdsService(EmployeeRepository employeeRepository,
                             EmployeeSalaryAssignmentRepository assignmentRepository,
                             EmployeeSalaryAssignmentLineRepository assignmentLineRepository,
                             EmployeeTaxRegimeSelectionRepository regimeSelectionRepository,
                             EmployeeTaxDeclarationRepository declarationRepository,
                             PayrollTaxConfigRepository taxConfigRepository,
                             PayrollTaxSlabRepository taxSlabRepository,
                             PayrollTaxRuleRepository taxRuleRepository,
                             PayrollTdsCalculationRepository tdsCalculationRepository,
                             PayrollPeriodRepository payrollPeriodRepository,
                             PayrollRunRepository payrollRunRepository,
                             PayrollRunItemRepository payrollRunItemRepository,
                             PayrollRunItemLineRepository payrollRunItemLineRepository,
                             SalaryComponentRepository salaryComponentRepository,
                             ChartOfAccountRepository accountRepository,
                             PayrollTdsCalculationEngine engine,
                             ObjectMapper objectMapper,
                             AuditLogService auditLogService) {
        this.employeeRepository = employeeRepository;
        this.assignmentRepository = assignmentRepository;
        this.assignmentLineRepository = assignmentLineRepository;
        this.regimeSelectionRepository = regimeSelectionRepository;
        this.declarationRepository = declarationRepository;
        this.taxConfigRepository = taxConfigRepository;
        this.taxSlabRepository = taxSlabRepository;
        this.taxRuleRepository = taxRuleRepository;
        this.tdsCalculationRepository = tdsCalculationRepository;
        this.payrollPeriodRepository = payrollPeriodRepository;
        this.payrollRunRepository = payrollRunRepository;
        this.payrollRunItemRepository = payrollRunItemRepository;
        this.payrollRunItemLineRepository = payrollRunItemLineRepository;
        this.salaryComponentRepository = salaryComponentRepository;
        this.accountRepository = accountRepository;
        this.engine = engine;
        this.objectMapper = objectMapper;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public PayrollTdsCalculationResponse estimateEmployeeTds(UUID organizationId, PayrollTdsEstimateRequest request,
                                                             UUID actorUserId, String actorEmail) {
        Employee emp = employeeRepository.findByIdAndOrganizationId(request.getEmployeeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        String fy = request.getFinancialYear().trim();

        EmployeeTaxRegimeSelection selection = regimeSelectionRepository
                .findByOrganizationIdAndEmployeeIdAndFinancialYearAndStatus(
                        organizationId, emp.getId(), fy, TaxRegimeSelectionStatus.ACTIVE)
                .orElseThrow(() -> new IllegalStateException(
                        "No active tax regime selected for employee " + emp.getEmployeeCode() + " in FY " + fy));

        PayrollTaxConfig cfg = taxConfigRepository
                .findByOrganizationIdAndFinancialYearAndRegimeAndStatus(
                        organizationId, fy, selection.getRegime(), TaxConfigStatus.ACTIVE)
                .orElseThrow(() -> new IllegalStateException(
                        "No active tax configuration found for FY " + fy + " and regime " + selection.getRegime()));

        List<PayrollTaxSlab> slabs = taxSlabRepository
                .findByOrganizationIdAndTaxConfigIdOrderByDisplayOrderAscLowerBoundAsc(organizationId, cfg.getId());
        List<PayrollTaxRule> rules = taxRuleRepository
                .findByOrganizationIdAndTaxConfigIdOrderByDisplayOrderAsc(organizationId, cfg.getId());

        List<EmployeeTaxDeclaration> approvedDecls = declarationRepository
                .findByOrganizationIdAndEmployeeIdAndFinancialYearAndStatus(
                        organizationId, emp.getId(), fy, TaxDeclarationStatus.APPROVED);

        int remainingPeriods = computeRemainingPeriods(emp, cfg, request.getRemainingPeriods(), request.getPayrollPeriodId(), organizationId);
        BigDecimal projectedAnnualGross = projectAnnualTaxableEarnings(organizationId, emp, cfg, remainingPeriods);

        BigDecimal priorOrgTds = computePriorFinalizedTds(organizationId, emp.getId(), cfg);

        PayrollTdsCalculationEngine.TaxCalculationInput calcInput = new PayrollTdsCalculationEngine.TaxCalculationInput(
                cfg, slabs, rules, projectedAnnualGross, approvedDecls, priorOrgTds, remainingPeriods
        );

        PayrollTdsCalculationEngine.TaxCalculationResult result = engine.calculate(calcInput);

        PayrollTdsCalculation entity = new PayrollTdsCalculation();
        entity.setOrganizationId(organizationId);
        entity.setEmployeeId(emp.getId());
        entity.setFinancialYear(fy);
        entity.setPayrollPeriodId(request.getPayrollPeriodId());
        entity.setPayrollRunId(request.getPayrollRunId());
        entity.setRegime(selection.getRegime());
        entity.setTaxConfigId(cfg.getId());
        entity.setConfigVersion(cfg.getConfigVersion());
        entity.setProjectedAnnualGross(result.projectedAnnualGross());
        entity.setProjectedTaxableSalary(result.projectedTaxableSalary());
        entity.setEligibleDeductions(result.eligibleDeductions());
        entity.setExemptions(result.exemptions());
        entity.setTaxableIncome(result.taxableIncome());
        entity.setTaxBeforeRebate(result.taxBeforeRebate());
        entity.setRebateAmount(result.rebateAmount());
        entity.setSurchargeAmount(result.surchargeAmount());
        entity.setMarginalReliefAmount(result.marginalReliefAmount());
        entity.setCessAmount(result.cessAmount());
        entity.setAnnualEstimatedTax(result.annualEstimatedTax());
        entity.setTdsAlreadyDeducted(result.tdsAlreadyDeducted());
        entity.setRemainingEstimatedTax(result.remainingEstimatedTax());
        entity.setRemainingPeriods(result.remainingPeriods());
        entity.setSuggestedMonthlyTds(result.suggestedMonthlyTds());
        entity.setCalculationStatus(PayrollItemCalculationStatus.CALCULATED);
        entity.setRecalculationOfId(request.getRecalculationOfId());
        entity.setCalculatedBy(actorUserId);
        entity.setCalculatedAt(OffsetDateTime.now());
        entity.setInputSnapshotJson(toJsonSafe(Map.of(
                "employeeId", emp.getId().toString(),
                "financialYear", fy,
                "regime", selection.getRegime().name(),
                "configId", cfg.getId().toString(),
                "configVersion", cfg.getConfigVersion(),
                "projectedAnnualGross", projectedAnnualGross,
                "remainingPeriods", remainingPeriods
        )));
        entity.setOutputSnapshotJson(toJsonSafe(result));

        PayrollTdsCalculation saved = tdsCalculationRepository.save(entity);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_TDS_CALCULATED",
                "Calculated TDS estimate " + saved.getId() + " for employee " + emp.getEmployeeCode() + " FY " + fy);

        return toResponse(saved, emp);
    }

    @Transactional
    public List<PayrollTdsCalculationResponse> applyTdsToPayrollRun(UUID organizationId, UUID runId,
                                                                    ApplyTdsToRunRequest request,
                                                                    UUID actorUserId, String actorEmail) {
        PayrollRun run = payrollRunRepository.findByIdAndOrganizationIdForUpdate(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        if (run.getStatus() != PayrollRunStatus.CALCULATED) {
            throw new IllegalStateException("TDS can only be applied to CALCULATED non-finalized payroll runs (current: " + run.getStatus() + ")");
        }

        SalaryComponent tdsComp = salaryComponentRepository.findByIdAndOrganizationId(request.getTdsComponentId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("TDS salary component not found"));
        if (!tdsComp.isActive() || tdsComp.getCategory() != SalaryComponentCategory.DEDUCTION) {
            throw new IllegalArgumentException("TDS component must be an active DEDUCTION salary component");
        }
        if (tdsComp.getGlAccountId() == null) {
            throw new IllegalArgumentException("TDS component must be mapped to a TDS Payable LIABILITY GL account");
        }
        ChartOfAccount tdsAcct = accountRepository.findById(tdsComp.getGlAccountId())
                .orElseThrow(() -> new IllegalArgumentException("TDS GL account not found"));
        if (!organizationId.equals(tdsAcct.getOrganizationId()) || tdsAcct.getAccountType() != AccountType.LIABILITY) {
            throw new IllegalArgumentException("TDS component GL account must belong to the organization and have type LIABILITY");
        }

        PayrollPeriod period = payrollPeriodRepository.findByIdAndOrganizationId(run.getPayrollPeriodId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));

        List<PayrollRunItem> items = payrollRunItemRepository
                .findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(organizationId, runId);
        List<PayrollTdsCalculationResponse> results = new ArrayList<>();

        BigDecimal runTotalDeductions = BigDecimal.ZERO;
        BigDecimal runTotalNetPayable = BigDecimal.ZERO;

        for (PayrollRunItem item : items) {
            if (item.getCalculationStatus() != PayrollItemCalculationStatus.CALCULATED) {
                continue;
            }

            PayrollTdsEstimateRequest estReq = new PayrollTdsEstimateRequest();
            estReq.setEmployeeId(item.getEmployeeId());
            estReq.setFinancialYear(request.getFinancialYear().trim());
            estReq.setPayrollPeriodId(period.getId());
            estReq.setPayrollRunId(run.getId());

            PayrollTdsCalculationResponse calcResp = estimateEmployeeTds(organizationId, estReq, actorUserId, actorEmail);
            results.add(calcResp);

            List<PayrollRunItemLine> lines = payrollRunItemLineRepository
                    .findByOrganizationIdAndPayrollRunItemIdOrderBySegmentStartAscDisplayOrderAsc(organizationId, item.getId());
            // Remove any prior TDS line for this component before inserting updated line
            for (PayrollRunItemLine existingLine : lines) {
                if (tdsComp.getId().equals(existingLine.getSalaryComponentId())) {
                    payrollRunItemLineRepository.delete(existingLine);
                }
            }
            payrollRunItemLineRepository.flush();

            BigDecimal monthlyTds = calcResp.getSuggestedMonthlyTds();
            if (monthlyTds.compareTo(BigDecimal.ZERO) > 0) {
                PayrollRunItemLine tdsLine = new PayrollRunItemLine();
                tdsLine.setOrganizationId(organizationId);
                tdsLine.setPayrollRunItemId(item.getId());
                tdsLine.setAssignmentId(item.getPrimaryAssignmentId());
                tdsLine.setSegmentStart(period.getPeriodStart());
                tdsLine.setSegmentEnd(period.getPeriodEnd());
                tdsLine.setSegmentDays(item.getEligibleDays());
                tdsLine.setSalaryComponentId(tdsComp.getId());
                tdsLine.setComponentCode(tdsComp.getCode());
                tdsLine.setComponentName(tdsComp.getName());
                tdsLine.setCategory(SalaryComponentCategory.DEDUCTION);
                tdsLine.setCalculationMethod(SalaryCalculationMethod.FIXED);
                tdsLine.setTaxable(false);
                tdsLine.setConfiguredAmount(monthlyTds);
                tdsLine.setCalculatedAmount(monthlyTds);
                tdsLine.setGlAccountId(tdsComp.getGlAccountId());
                tdsLine.setDisplayOrder(99);
                payrollRunItemLineRepository.save(tdsLine);
            }

            List<PayrollRunItemLine> updatedLines = payrollRunItemLineRepository
                    .findByOrganizationIdAndPayrollRunItemIdOrderBySegmentStartAscDisplayOrderAsc(organizationId, item.getId());
            BigDecimal itemDeductions = updatedLines.stream()
                    .filter(l -> l.getCategory() == SalaryComponentCategory.DEDUCTION)
                    .map(PayrollRunItemLine::getCalculatedAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            item.setTotalDeductions(itemDeductions);
            item.setNetPayable(item.getTotalEarnings().subtract(itemDeductions));
            payrollRunItemRepository.save(item);

            runTotalDeductions = runTotalDeductions.add(itemDeductions);
            runTotalNetPayable = runTotalNetPayable.add(item.getNetPayable());
        }

        run.setTotalDeductions(runTotalDeductions);
        run.setTotalNetPayable(runTotalNetPayable);
        payrollRunRepository.save(run);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_TDS_APPLIED_TO_RUN",
                "Applied TDS deductions to payroll run " + run.getId());
        return results;
    }

    @Transactional(readOnly = true)
    public List<PayrollTdsCalculationResponse> listEmployeeHistory(UUID organizationId, UUID employeeId, String financialYear) {
        Employee emp = employeeRepository.findByIdAndOrganizationId(employeeId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        return tdsCalculationRepository
                .findByOrganizationIdAndEmployeeIdAndFinancialYearOrderByCalculatedAtDesc(
                        organizationId, employeeId, financialYear.trim())
                .stream()
                .map(c -> toResponse(c, emp))
                .toList();
    }

    private int computeRemainingPeriods(Employee emp, PayrollTaxConfig cfg, Integer explicitRemaining,
                                        UUID periodId, UUID orgId) {
        if (explicitRemaining != null && explicitRemaining >= 1) {
            return explicitRemaining;
        }
        LocalDate refDate = cfg.getEffectiveStartDate();
        if (periodId != null) {
            refDate = payrollPeriodRepository.findByIdAndOrganizationId(periodId, orgId)
                    .map(PayrollPeriod::getPeriodStart)
                    .orElse(refDate);
        }
        if (emp.getJoiningDate() != null && emp.getJoiningDate().isAfter(refDate)) {
            refDate = emp.getJoiningDate();
        }
        if (refDate.isAfter(cfg.getEffectiveEndDate())) {
            return 1;
        }
        long months = ChronoUnit.MONTHS.between(refDate.withDayOfMonth(1), cfg.getEffectiveEndDate().withDayOfMonth(1)) + 1;
        return (int) Math.max(1, Math.min(12, months));
    }

    private BigDecimal projectAnnualTaxableEarnings(UUID orgId, Employee emp, PayrollTaxConfig cfg, int remainingPeriods) {
        List<EmployeeSalaryAssignment> assignments = assignmentRepository
                .findByOrganizationIdAndEmployeeIdAndStatusNot(orgId, emp.getId(), SalaryAssignmentStatus.CANCELLED);
        if (assignments.isEmpty()) {
            throw new IllegalStateException("No salary assignment found for employee " + emp.getEmployeeCode());
        }
        EmployeeSalaryAssignment latest = assignments.stream()
                .max(Comparator.comparing(EmployeeSalaryAssignment::getEffectiveFrom))
                .orElseThrow();

        List<EmployeeSalaryAssignmentLine> lines = assignmentLineRepository
                .findByOrganizationIdAndAssignmentIdOrderByDisplayOrderAsc(orgId, latest.getId());

        BigDecimal basicMonthly = BigDecimal.ZERO;
        for (EmployeeSalaryAssignmentLine l : lines) {
            if ("BASIC".equalsIgnoreCase(l.getComponentCode()) && l.getAmount() != null) {
                basicMonthly = l.getAmount();
            }
        }
        BigDecimal monthlyTaxable = BigDecimal.ZERO;
        for (EmployeeSalaryAssignmentLine l : lines) {
            if (l.getCategory() != SalaryComponentCategory.EARNING || !l.isTaxable()) {
                continue;
            }
            if (l.getCalculationMethod() == SalaryCalculationMethod.FIXED && l.getAmount() != null) {
                monthlyTaxable = monthlyTaxable.add(l.getAmount());
            } else if (l.getCalculationMethod() == SalaryCalculationMethod.PERCENT_OF_BASIC && l.getPercentage() != null) {
                monthlyTaxable = monthlyTaxable.add(basicMonthly.multiply(l.getPercentage()).divide(HUNDRED, 4, RoundingMode.HALF_UP));
            }
        }
        // Account for mid-year joining: max 12 months, or months from max(fyStart, joiningDate) to fyEnd
        LocalDate start = cfg.getEffectiveStartDate();
        if (emp.getJoiningDate() != null && emp.getJoiningDate().isAfter(start)) {
            start = emp.getJoiningDate();
        }
        long activeMonthsInFy = start.isAfter(cfg.getEffectiveEndDate())
                ? 0
                : Math.min(12, ChronoUnit.MONTHS.between(start.withDayOfMonth(1), cfg.getEffectiveEndDate().withDayOfMonth(1)) + 1);
        return monthlyTaxable.multiply(BigDecimal.valueOf(Math.max(activeMonthsInFy, remainingPeriods)));
    }

    private BigDecimal computePriorFinalizedTds(UUID orgId, UUID empId, PayrollTaxConfig cfg) {
        List<PayrollTdsCalculation> prior = tdsCalculationRepository
                .findByOrganizationIdAndEmployeeIdAndFinancialYearOrderByCalculatedAtDesc(orgId, empId, cfg.getFinancialYear());
        BigDecimal sum = BigDecimal.ZERO;
        Set<UUID> seenRuns = new HashSet<>();
        for (PayrollTdsCalculation c : prior) {
            if (c.getPayrollRunId() != null && seenRuns.add(c.getPayrollRunId())) {
                PayrollRun run = payrollRunRepository.findByIdAndOrganizationId(c.getPayrollRunId(), orgId).orElse(null);
                if (run != null && run.getStatus() == PayrollRunStatus.FINALIZED) {
                    sum = sum.add(c.getSuggestedMonthlyTds());
                }
            }
        }
        return sum;
    }

    private String toJsonSafe(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private PayrollTdsCalculationResponse toResponse(PayrollTdsCalculation c, Employee emp) {
        PayrollTdsCalculationResponse r = new PayrollTdsCalculationResponse();
        r.setId(c.getId());
        r.setOrganizationId(c.getOrganizationId());
        r.setEmployeeId(c.getEmployeeId());
        r.setEmployeeCode(emp != null ? emp.getEmployeeCode() : null);
        r.setEmployeeName(emp != null ? emp.getFirstName() + " " + emp.getLastName() : null);
        r.setFinancialYear(c.getFinancialYear());
        r.setPayrollPeriodId(c.getPayrollPeriodId());
        r.setPayrollRunId(c.getPayrollRunId());
        r.setRegime(c.getRegime());
        r.setTaxConfigId(c.getTaxConfigId());
        r.setConfigVersion(c.getConfigVersion());
        r.setProjectedAnnualGross(c.getProjectedAnnualGross());
        r.setProjectedTaxableSalary(c.getProjectedTaxableSalary());
        r.setEligibleDeductions(c.getEligibleDeductions());
        r.setExemptions(c.getExemptions());
        r.setTaxableIncome(c.getTaxableIncome());
        r.setTaxBeforeRebate(c.getTaxBeforeRebate());
        r.setRebateAmount(c.getRebateAmount());
        r.setSurchargeAmount(c.getSurchargeAmount());
        r.setMarginalReliefAmount(c.getMarginalReliefAmount());
        r.setCessAmount(c.getCessAmount());
        r.setAnnualEstimatedTax(c.getAnnualEstimatedTax());
        r.setTdsAlreadyDeducted(c.getTdsAlreadyDeducted());
        r.setRemainingEstimatedTax(c.getRemainingEstimatedTax());
        r.setRemainingPeriods(c.getRemainingPeriods());
        r.setSuggestedMonthlyTds(c.getSuggestedMonthlyTds());
        r.setCalculationStatus(c.getCalculationStatus());
        r.setErrorMessage(c.getErrorMessage());
        r.setInputSnapshotJson(c.getInputSnapshotJson());
        r.setOutputSnapshotJson(c.getOutputSnapshotJson());
        r.setRecalculationOfId(c.getRecalculationOfId());
        r.setCalculatedBy(c.getCalculatedBy());
        r.setCalculatedAt(c.getCalculatedAt());
        return r;
    }
}
