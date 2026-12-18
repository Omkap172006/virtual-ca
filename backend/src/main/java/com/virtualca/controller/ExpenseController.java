package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.hr.*;
import com.virtualca.model.hr.ExpenseClaimStatus;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.ExpenseCategoryService;
import com.virtualca.service.hr.ExpenseClaimService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/expenses")
public class ExpenseController {

    private final ExpenseCategoryService categoryService;
    private final ExpenseClaimService claimService;

    public ExpenseController(ExpenseCategoryService categoryService, ExpenseClaimService claimService) {
        this.categoryService = categoryService;
        this.claimService = claimService;
    }

    // ---- Categories ----

    @GetMapping("/categories")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<ExpenseCategoryResponse>> listCategories(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "activeOnly", required = false) Boolean activeOnly,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(categoryService.list(orgId, activeOnly));
    }

    @GetMapping("/categories/{categoryId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ExpenseCategoryResponse> getCategory(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("categoryId") UUID categoryId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(categoryService.getById(orgId, categoryId));
    }

    @PostMapping("/categories")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ExpenseCategoryResponse> createCategory(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody ExpenseCategoryRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(categoryService.create(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/categories/{categoryId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ExpenseCategoryResponse> updateCategory(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("categoryId") UUID categoryId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody ExpenseCategoryRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                categoryService.update(orgId, categoryId, request, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/categories/{categoryId}/activate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ExpenseCategoryResponse> activateCategory(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("categoryId") UUID categoryId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                categoryService.setActive(orgId, categoryId, true, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/categories/{categoryId}/deactivate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ExpenseCategoryResponse> deactivateCategory(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("categoryId") UUID categoryId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                categoryService.setActive(orgId, categoryId, false, principal.getId(), principal.getEmail()));
    }

    @DeleteMapping("/categories/{categoryId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Void> deleteCategory(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("categoryId") UUID categoryId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        categoryService.delete(orgId, categoryId, principal.getId(), principal.getEmail());
        return ResponseEntity.noContent().build();
    }

    // ---- Claims ----

    @GetMapping("/claims")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PaginatedResponse<ExpenseClaimResponse>> searchClaims(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "employeeId", required = false) UUID employeeId,
            @RequestParam(value = "status", required = false) ExpenseClaimStatus status,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(claimService.search(orgId, employeeId, status, fromDate, toDate, page, size));
    }

    @GetMapping("/claims/{claimId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ExpenseClaimResponse> getClaim(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("claimId") UUID claimId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(claimService.getById(orgId, claimId));
    }

    @PostMapping("/claims")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ExpenseClaimResponse> createClaim(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody ExpenseClaimRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(claimService.createDraft(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/claims/{claimId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ExpenseClaimResponse> updateClaim(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("claimId") UUID claimId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody ExpenseClaimRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                claimService.updateDraft(orgId, claimId, request, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/claims/{claimId}/submit")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ExpenseClaimResponse> submitClaim(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("claimId") UUID claimId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                claimService.submitClaim(orgId, claimId, principal.getId(), principal.getEmail()));
    }
}
