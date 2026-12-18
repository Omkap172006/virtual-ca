package com.virtualca.service.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.*;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class EmployeeSelfService {

    private final EmployeeRepository employeeRepository;
    private final EmployeeTaxDeclarationRepository declarationRepository;
    private final DepartmentRepository departmentRepository;
    private final DesignationRepository designationRepository;
    private final EmployeeSalaryAssignmentService assignmentService;
    private final PayrollRunRepository runRepository;
    private final PayrollPeriodRepository periodRepository;
    private final PayrollRunItemRepository itemRepository;
    private final PayrollReportService reportService;
    private final PayrollExportService exportService;
    private final EmployeeTaxDeclarationService declarationService;
    private final PayrollTdsService tdsService;
    private final ExpenseCategoryService expenseCategoryService;
    private final ExpenseClaimService expenseClaimService;
    private final ExpenseClaimRepository expenseClaimRepository;
    private final AuditLogService auditLogService;

    public EmployeeSelfService(EmployeeRepository employeeRepository,
                               EmployeeTaxDeclarationRepository declarationRepository,
                               DepartmentRepository departmentRepository,
                               DesignationRepository designationRepository,
                               EmployeeSalaryAssignmentService assignmentService,
                               PayrollRunRepository runRepository,
                               PayrollPeriodRepository periodRepository,
                               PayrollRunItemRepository itemRepository,
                               PayrollReportService reportService,
                               PayrollExportService exportService,
                               EmployeeTaxDeclarationService declarationService,
                               PayrollTdsService tdsService,
                               ExpenseCategoryService expenseCategoryService,
                               ExpenseClaimService expenseClaimService,
                               ExpenseClaimRepository expenseClaimRepository,
                               AuditLogService auditLogService) {
        this.employeeRepository = employeeRepository;
        this.declarationRepository = declarationRepository;
        this.departmentRepository = departmentRepository;
        this.designationRepository = designationRepository;
        this.assignmentService = assignmentService;
        this.runRepository = runRepository;
        this.periodRepository = periodRepository;
        this.itemRepository = itemRepository;
        this.reportService = reportService;
        this.exportService = exportService;
        this.declarationService = declarationService;
        this.tdsService = tdsService;
        this.expenseCategoryService = expenseCategoryService;
        this.expenseClaimService = expenseClaimService;
        this.expenseClaimRepository = expenseClaimRepository;
        this.auditLogService = auditLogService;
    }

    private Employee resolveLinkedEmployee(UUID orgId, UUID userId) {
        return employeeRepository.findByOrganizationIdAndUserId(orgId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("No employee profile is linked to your user account in this organization"));
    }

    @Transactional(readOnly = true)
    public EmployeeResponse getMyProfile(UUID orgId, UUID userId) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        EmployeeResponse r = new EmployeeResponse();
        r.setId(e.getId());
        r.setOrganizationId(e.getOrganizationId());
        r.setEmployeeCode(e.getEmployeeCode());
        r.setFirstName(e.getFirstName());
        r.setMiddleName(e.getMiddleName());
        r.setLastName(e.getLastName());
        r.setFullName(e.getFirstName() + " " + e.getLastName());
        r.setWorkEmail(e.getWorkEmail());
        r.setPhone(e.getPhone());
        r.setDepartmentId(e.getDepartmentId());
        if (e.getDepartmentId() != null) {
            departmentRepository.findByIdAndOrganizationId(e.getDepartmentId(), orgId).ifPresent(d -> r.setDepartmentName(d.getName()));
        }
        r.setDesignationId(e.getDesignationId());
        if (e.getDesignationId() != null) {
            designationRepository.findByIdAndOrganizationId(e.getDesignationId(), orgId).ifPresent(d -> r.setDesignationName(d.getName()));
        }
        r.setJoiningDate(e.getJoiningDate());
        r.setExitDate(e.getExitDate());
        r.setEmploymentStatus(e.getEmploymentStatus());
        r.setEmploymentType(e.getEmploymentType());
        r.setWorkLocation(e.getWorkLocation());
        r.setHasPan(false);
        r.setHasBankAccount(false);
        return r;
    }

    @Transactional
    public List<EmployeeSalaryAssignmentResponse> getMySalaryStructures(UUID orgId, UUID userId, String actorEmail) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        auditLogService.logEvent(orgId, userId, actorEmail, "HR_SELF_SERVICE_SALARY_VIEWED",
                "Employee " + e.getEmployeeCode() + " viewed own salary structure");
        return assignmentService.listAssignments(orgId, e.getId());
    }

    @Transactional(readOnly = true)
    public List<PayrollRunResponse> listMyFinalizedPayslips(UUID orgId, UUID userId) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        return itemRepository.findByOrganizationIdAndEmployeeIdOrderByCreatedAtDesc(orgId, e.getId())
                .stream()
                .filter(i -> i.getCalculationStatus() == PayrollItemCalculationStatus.CALCULATED)
                .map(i -> {
                    PayrollRun run = runRepository.findByIdAndOrganizationId(i.getPayrollRunId(), orgId).orElse(null);
                    if (run == null || run.getStatus() != PayrollRunStatus.FINALIZED) {
                        return null;
                    }
                    PayrollPeriod period = periodRepository.findByIdAndOrganizationId(run.getPayrollPeriodId(), orgId).orElse(null);
                    PayrollRunResponse resp = new PayrollRunResponse();
                    resp.setId(run.getId());
                    resp.setOrganizationId(orgId);
                    resp.setPayrollPeriodId(run.getPayrollPeriodId());
                    resp.setPeriodName(period != null ? period.getPeriodName() : null);
                    resp.setPeriodStart(period != null ? period.getPeriodStart() : null);
                    resp.setPeriodEnd(period != null ? period.getPeriodEnd() : null);
                    resp.setRunNumber(run.getRunNumber());
                    resp.setStatus(run.getStatus());
                    resp.setTotalEarnings(i.getTotalEarnings());
                    resp.setTotalDeductions(i.getTotalDeductions());
                    resp.setTotalEmployerContributions(i.getTotalEmployerContributions());
                    resp.setTotalNetPayable(i.getNetPayable());
                    resp.setFinalizedAt(run.getFinalizedAt());
                    return resp;
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    @Transactional
    public EmployeeSalaryStatementResponse getMySalaryStatement(UUID orgId, UUID userId, String actorEmail, UUID runId) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        auditLogService.logEvent(orgId, userId, actorEmail, "HR_SELF_SERVICE_STATEMENT_VIEWED",
                "Employee " + e.getEmployeeCode() + " viewed salary statement for run " + runId);
        return reportService.getSalaryStatement(orgId, runId, e.getId());
    }

    @Transactional
    public byte[] exportMySalaryStatementPdf(UUID orgId, UUID userId, String actorEmail, UUID runId) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        auditLogService.logEvent(orgId, userId, actorEmail, "HR_SELF_SERVICE_STATEMENT_PDF",
                "Employee " + e.getEmployeeCode() + " downloaded salary statement PDF for run " + runId);
        return exportService.exportSalaryStatementPdf(orgId, runId, e.getId());
    }

    @Transactional(readOnly = true)
    public List<EmployeeTaxRegimeSelectionResponse> getMyRegimeSelections(UUID orgId, UUID userId) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        return declarationService.listRegimeSelections(orgId, e.getId());
    }

    @Transactional
    public EmployeeTaxRegimeSelectionResponse selectMyRegime(UUID orgId, UUID userId, String actorEmail,
                                                             TaxRegime regime, String financialYear, String notes) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        EmployeeTaxRegimeSelectionRequest req = new EmployeeTaxRegimeSelectionRequest();
        req.setEmployeeId(e.getId());
        req.setFinancialYear(financialYear);
        req.setRegime(regime);
        req.setNotes(notes);
        return declarationService.selectRegime(orgId, req, userId, actorEmail);
    }

    @Transactional(readOnly = true)
    public List<EmployeeTaxDeclarationResponse> listMyDeclarations(UUID orgId, UUID userId, String financialYear) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        return declarationService.listDeclarations(orgId, financialYear, e.getId());
    }

    @Transactional
    public EmployeeTaxDeclarationResponse createMyDeclaration(UUID orgId, UUID userId, String actorEmail,
                                                              EmployeeTaxDeclarationRequest request) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        request.setEmployeeId(e.getId());
        return declarationService.createDeclaration(orgId, request, userId, actorEmail);
    }

    @Transactional
    public EmployeeTaxDeclarationResponse submitMyDeclaration(UUID orgId, UUID userId, String actorEmail, UUID declarationId) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        EmployeeTaxDeclaration decl = declarationRepository.findByIdAndOrganizationIdForUpdate(declarationId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Tax declaration not found for your employee profile"));
        if (!e.getId().equals(decl.getEmployeeId())) {
            throw new ResourceNotFoundException("Tax declaration not found for your employee profile");
        }
        return declarationService.submitDeclaration(orgId, declarationId, userId, actorEmail);
    }

    @Transactional(readOnly = true)
    public List<PayrollTdsCalculationResponse> listMyTdsSummaries(UUID orgId, UUID userId, String financialYear) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        return tdsService.listEmployeeHistory(orgId, e.getId(), financialYear);
    }

    // ---- Stage 14B: Self-Service Expenses ----

    @Transactional(readOnly = true)
    public List<ExpenseCategoryResponse> listActiveExpenseCategories(UUID orgId, UUID userId) {
        resolveLinkedEmployee(orgId, userId);
        return expenseCategoryService.list(orgId, true);
    }

    @Transactional(readOnly = true)
    public List<ExpenseClaimResponse> listMyExpenseClaims(UUID orgId, UUID userId) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        return expenseClaimService.listForEmployee(orgId, e.getId());
    }

    @Transactional(readOnly = true)
    public ExpenseClaimResponse getMyExpenseClaim(UUID orgId, UUID userId, UUID claimId) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        ExpenseClaim claim = expenseClaimRepository.findByIdAndOrganizationId(claimId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));
        if (!e.getId().equals(claim.getEmployeeId())) {
            throw new ResourceNotFoundException("Expense claim not found");
        }
        return expenseClaimService.getById(orgId, claimId);
    }

    @Transactional
    public ExpenseClaimResponse createMyExpenseClaim(UUID orgId, UUID userId, String actorEmail, ExpenseClaimRequest request) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        request.setEmployeeId(e.getId());
        return expenseClaimService.createDraft(orgId, request, userId, actorEmail);
    }

    @Transactional
    public ExpenseClaimResponse updateMyExpenseClaim(UUID orgId, UUID userId, String actorEmail, UUID claimId, ExpenseClaimRequest request) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        ExpenseClaim claim = expenseClaimRepository.findByIdAndOrganizationIdForUpdate(claimId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));
        if (!e.getId().equals(claim.getEmployeeId())) {
            throw new ResourceNotFoundException("Expense claim not found");
        }
        request.setEmployeeId(e.getId());
        return expenseClaimService.updateDraft(orgId, claimId, request, userId, actorEmail);
    }

    @Transactional
    public ExpenseClaimResponse submitMyExpenseClaim(UUID orgId, UUID userId, String actorEmail, UUID claimId) {
        Employee e = resolveLinkedEmployee(orgId, userId);
        ExpenseClaim claim = expenseClaimRepository.findByIdAndOrganizationIdForUpdate(claimId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));
        if (!e.getId().equals(claim.getEmployeeId())) {
            throw new ResourceNotFoundException("Expense claim not found");
        }
        return expenseClaimService.submitClaim(orgId, claimId, userId, actorEmail);
    }
}
