package com.virtualca.controller;

import com.virtualca.dto.hr.*;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.EmployeeTaxDeclarationService;
import com.virtualca.service.hr.PayrollTaxConfigService;
import com.virtualca.service.hr.PayrollTdsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/payroll")
public class PayrollTdsController {

    private final PayrollTaxConfigService taxConfigService;
    private final EmployeeTaxDeclarationService declarationService;
    private final PayrollTdsService tdsService;

    public PayrollTdsController(PayrollTaxConfigService taxConfigService,
                                EmployeeTaxDeclarationService declarationService,
                                PayrollTdsService tdsService) {
        this.taxConfigService = taxConfigService;
        this.declarationService = declarationService;
        this.tdsService = tdsService;
    }

    // ---- Tax Configurations ----

    @GetMapping("/tax-configurations")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollTaxConfigResponse>> listTaxConfigs(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "financialYear", required = false) String financialYear,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(taxConfigService.list(orgId, financialYear));
    }

    @GetMapping("/tax-configurations/{configId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollTaxConfigResponse> getTaxConfig(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("configId") UUID configId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(taxConfigService.getById(orgId, configId));
    }

    @PostMapping("/tax-configurations")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollTaxConfigResponse> createDraftTaxConfig(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PayrollTaxConfigRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(taxConfigService.createDraft(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/tax-configurations/{configId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollTaxConfigResponse> updateDraftTaxConfig(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("configId") UUID configId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PayrollTaxConfigRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                taxConfigService.updateDraft(orgId, configId, request, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/tax-configurations/{configId}/publish")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollTaxConfigResponse> publishTaxConfig(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("configId") UUID configId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(taxConfigService.publish(orgId, configId, principal.getId(), principal.getEmail()));
    }

    // ---- Regime Selections ----

    @GetMapping("/tax-regime-selections/employees/{employeeId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<EmployeeTaxRegimeSelectionResponse>> listRegimeSelections(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("employeeId") UUID employeeId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(declarationService.listRegimeSelections(orgId, employeeId));
    }

    @PostMapping("/tax-regime-selections")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<EmployeeTaxRegimeSelectionResponse> selectRegime(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody EmployeeTaxRegimeSelectionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(declarationService.selectRegime(orgId, request, principal.getId(), principal.getEmail()));
    }

    // ---- Employee Tax Declarations ----

    @GetMapping("/tax-declarations")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<EmployeeTaxDeclarationResponse>> listDeclarations(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("financialYear") String financialYear,
            @RequestParam(value = "employeeId", required = false) UUID employeeId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(declarationService.listDeclarations(orgId, financialYear, employeeId));
    }

    @PostMapping("/tax-declarations")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<EmployeeTaxDeclarationResponse> createDeclaration(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody EmployeeTaxDeclarationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(declarationService.createDeclaration(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/tax-declarations/{declarationId}/submit")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<EmployeeTaxDeclarationResponse> submitDeclaration(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("declarationId") UUID declarationId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                declarationService.submitDeclaration(orgId, declarationId, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/tax-declarations/{declarationId}/approve")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<EmployeeTaxDeclarationResponse> approveDeclaration(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("declarationId") UUID declarationId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody(required = false) EmployeeTaxDeclarationApproveRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                declarationService.approveDeclaration(orgId, declarationId, request, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/tax-declarations/{declarationId}/reject")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<EmployeeTaxDeclarationResponse> rejectDeclaration(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("declarationId") UUID declarationId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PayrollReasonRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                declarationService.rejectDeclaration(orgId, declarationId, request.getReason(), principal.getId(), principal.getEmail()));
    }

    // ---- Tax Calculations & Payroll Run Integration ----

    @PostMapping("/tax-calculations/estimate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollTdsCalculationResponse> estimateTds(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PayrollTdsEstimateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tdsService.estimateEmployeeTds(orgId, request, principal.getId(), principal.getEmail()));
    }

    @GetMapping("/tax-calculations/employees/{employeeId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollTdsCalculationResponse>> listEmployeeTdsHistory(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("employeeId") UUID employeeId,
            @RequestParam("financialYear") String financialYear,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(tdsService.listEmployeeHistory(orgId, employeeId, financialYear));
    }

    @PostMapping("/tax-calculations/runs/{runId}/apply")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollTdsCalculationResponse>> applyTdsToRun(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody ApplyTdsToRunRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                tdsService.applyTdsToPayrollRun(orgId, runId, request, principal.getId(), principal.getEmail()));
    }
}
