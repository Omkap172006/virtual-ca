package com.virtualca.controller;

import com.virtualca.dto.hr.*;
import com.virtualca.model.hr.TaxDeclarationCategoryType;
import com.virtualca.model.hr.TaxRegime;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.EmployeeSelfService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/self-service")
public class EmployeeSelfServiceController {

    private final EmployeeSelfService selfService;

    public EmployeeSelfServiceController(EmployeeSelfService selfService) {
        this.selfService = selfService;
    }

    @GetMapping("/profile")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<EmployeeResponse> getMyProfile(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(selfService.getMyProfile(orgId, principal.getId()));
    }

    @GetMapping("/salary-structure")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<EmployeeSalaryAssignmentResponse>> getMySalaryStructure(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(selfService.getMySalaryStructures(orgId, principal.getId(), principal.getEmail()));
    }

    @GetMapping("/payslips")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<PayrollRunResponse>> listMyPayslips(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(selfService.listMyFinalizedPayslips(orgId, principal.getId()));
    }

    @GetMapping("/payslips/{runId}/statement")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<EmployeeSalaryStatementResponse> getMySalaryStatement(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(selfService.getMySalaryStatement(orgId, principal.getId(), principal.getEmail(), runId));
    }

    @GetMapping("/payslips/{runId}/statement/pdf")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportMySalaryStatementPdf(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        byte[] bytes = selfService.exportMySalaryStatementPdf(orgId, principal.getId(), principal.getEmail(), runId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"my-salary-statement-" + runId + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }

    @GetMapping("/tax-regime")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<EmployeeTaxRegimeSelectionResponse>> getMyRegimes(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(selfService.getMyRegimeSelections(orgId, principal.getId()));
    }

    @PostMapping("/tax-regime")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<EmployeeTaxRegimeSelectionResponse> selectMyRegime(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody SelfServiceRegimeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(selfService.selectMyRegime(orgId, principal.getId(), principal.getEmail(),
                        request.getRegime(), request.getFinancialYear(), request.getNotes()));
    }

    @GetMapping("/tax-declarations")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<EmployeeTaxDeclarationResponse>> listMyDeclarations(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("financialYear") String financialYear,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(selfService.listMyDeclarations(orgId, principal.getId(), financialYear));
    }

    @PostMapping("/tax-declarations")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<EmployeeTaxDeclarationResponse> createMyDeclaration(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody SelfServiceDeclarationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EmployeeTaxDeclarationRequest mapped = new EmployeeTaxDeclarationRequest();
        mapped.setFinancialYear(request.getFinancialYear());
        mapped.setCategoryCode(request.getCategoryCode());
        mapped.setCategoryType(request.getCategoryType());
        mapped.setDeclaredAmount(request.getDeclaredAmount());
        mapped.setPreviousEmployerTds(request.getPreviousEmployerTds());
        mapped.setDescription(request.getDescription());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(selfService.createMyDeclaration(orgId, principal.getId(), principal.getEmail(), mapped));
    }

    public static class SelfServiceRegimeRequest {
        @NotBlank private String financialYear;
        @NotNull private TaxRegime regime;
        @Size(max = 500) private String notes;
        public String getFinancialYear() { return financialYear; }
        public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
        public TaxRegime getRegime() { return regime; }
        public void setRegime(TaxRegime regime) { this.regime = regime; }
        public String getNotes() { return notes; }
        public void setNotes(String notes) { this.notes = notes; }
    }

    public static class SelfServiceDeclarationRequest {
        @NotBlank private String financialYear;
        @NotBlank @Size(max = 50) private String categoryCode;
        @NotNull private TaxDeclarationCategoryType categoryType;
        @NotNull @DecimalMin("0.0") private BigDecimal declaredAmount;
        @DecimalMin("0.0") private BigDecimal previousEmployerTds;
        @Size(max = 500) private String description;
        public String getFinancialYear() { return financialYear; }
        public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
        public String getCategoryCode() { return categoryCode; }
        public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
        public TaxDeclarationCategoryType getCategoryType() { return categoryType; }
        public void setCategoryType(TaxDeclarationCategoryType categoryType) { this.categoryType = categoryType; }
        public BigDecimal getDeclaredAmount() { return declaredAmount; }
        public void setDeclaredAmount(BigDecimal declaredAmount) { this.declaredAmount = declaredAmount; }
        public BigDecimal getPreviousEmployerTds() { return previousEmployerTds; }
        public void setPreviousEmployerTds(BigDecimal previousEmployerTds) { this.previousEmployerTds = previousEmployerTds; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }

    @PostMapping("/tax-declarations/{declarationId}/submit")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<EmployeeTaxDeclarationResponse> submitMyDeclaration(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("declarationId") UUID declarationId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(selfService.submitMyDeclaration(orgId, principal.getId(), principal.getEmail(), declarationId));
    }

    @GetMapping("/tds-summary")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<PayrollTdsCalculationResponse>> listMyTdsSummaries(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("financialYear") String financialYear,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(selfService.listMyTdsSummaries(orgId, principal.getId(), financialYear));
    }

    // ---- Stage 14B: Self-Service Expenses ----

    @GetMapping("/expenses/categories")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<ExpenseCategoryResponse>> listActiveExpenseCategories(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(selfService.listActiveExpenseCategories(orgId, principal.getId()));
    }

    @GetMapping("/expenses/claims")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<ExpenseClaimResponse>> listMyExpenseClaims(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(selfService.listMyExpenseClaims(orgId, principal.getId()));
    }

    @GetMapping("/expenses/claims/{claimId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ExpenseClaimResponse> getMyExpenseClaim(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("claimId") UUID claimId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(selfService.getMyExpenseClaim(orgId, principal.getId(), claimId));
    }

    @PostMapping("/expenses/claims")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ExpenseClaimResponse> createMyExpenseClaim(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody SelfServiceExpenseClaimRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ExpenseClaimRequest mapped = new ExpenseClaimRequest();
        mapped.setClaimDate(request.getClaimDate());
        mapped.setDescription(request.getDescription());
        mapped.setLines(request.getLines());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(selfService.createMyExpenseClaim(orgId, principal.getId(), principal.getEmail(), mapped));
    }

    @PutMapping("/expenses/claims/{claimId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ExpenseClaimResponse> updateMyExpenseClaim(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("claimId") UUID claimId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody SelfServiceExpenseClaimRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ExpenseClaimRequest mapped = new ExpenseClaimRequest();
        mapped.setClaimDate(request.getClaimDate());
        mapped.setDescription(request.getDescription());
        mapped.setLines(request.getLines());
        return ResponseEntity.ok(
                selfService.updateMyExpenseClaim(orgId, principal.getId(), principal.getEmail(), claimId, mapped));
    }

    @PostMapping("/expenses/claims/{claimId}/submit")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ExpenseClaimResponse> submitMyExpenseClaim(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("claimId") UUID claimId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                selfService.submitMyExpenseClaim(orgId, principal.getId(), principal.getEmail(), claimId));
    }

    public static class SelfServiceExpenseClaimRequest {
        @NotNull private LocalDate claimDate;
        @Size(max = 500) private String description;
        @NotEmpty @Valid private List<ExpenseClaimLineRequest> lines;
        public LocalDate getClaimDate() { return claimDate; }
        public void setClaimDate(LocalDate claimDate) { this.claimDate = claimDate; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public List<ExpenseClaimLineRequest> getLines() { return lines; }
        public void setLines(List<ExpenseClaimLineRequest> lines) { this.lines = lines; }
    }
}
