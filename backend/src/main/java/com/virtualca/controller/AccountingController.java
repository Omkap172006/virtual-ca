package com.virtualca.controller;

import com.virtualca.dto.accounting.*;
import com.virtualca.model.accounting.JournalEntryStatus;
import com.virtualca.model.accounting.VoucherType;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.accounting.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import com.virtualca.security.OrganizationSecurityEvaluator;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounting")
public class AccountingController {

    private final IndustryTemplateService templateService;
    private final ChartOfAccountService coaService;
    private final AccountingPeriodService periodService;
    private final FinancialYearClosingService fyClosingService;
    private final DoubleEntryAccountingEngine doubleEntryEngine;
    private final VoucherService voucherService;
    private final FinancialReportService reportService;
    private final CustomerSupplierService customerSupplierService;
    private final OrganizationSecurityEvaluator orgSecurity;

    public AccountingController(IndustryTemplateService templateService,
                                ChartOfAccountService coaService,
                                AccountingPeriodService periodService,
                                FinancialYearClosingService fyClosingService,
                                DoubleEntryAccountingEngine doubleEntryEngine,
                                VoucherService voucherService,
                                FinancialReportService reportService,
                                CustomerSupplierService customerSupplierService,
                                OrganizationSecurityEvaluator orgSecurity) {
        this.templateService = templateService;
        this.coaService = coaService;
        this.periodService = periodService;
        this.fyClosingService = fyClosingService;
        this.doubleEntryEngine = doubleEntryEngine;
        this.voucherService = voucherService;
        this.reportService = reportService;
        this.customerSupplierService = customerSupplierService;
        this.orgSecurity = orgSecurity;
    }

    // 1. Templates & Initialization
    @GetMapping("/templates")
    public ResponseEntity<List<TemplateSummaryDto>> getAllTemplates() {
        return ResponseEntity.ok(templateService.getAllTemplates());
    }

    @GetMapping("/templates/{templateId}")
    public ResponseEntity<TemplateDetailDto> getTemplateDetails(@PathVariable("templateId") String templateId) {
        return ResponseEntity.ok(templateService.getTemplateDetails(templateId));
    }

    @PostMapping("/templates/{templateId}/apply")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ApplyTemplateResult> applyTemplate(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("templateId") String templateId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        ApplyTemplateResult result = coaService.applyTemplate(orgId, templateId, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(result);
    }

    @GetMapping("/templates/industries")
    public ResponseEntity<List<String>> getAvailableIndustries() {
        return ResponseEntity.ok(templateService.getAvailableIndustries());
    }

    @PostMapping("/initialize")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<ChartOfAccountResponse>> initializeAccounting(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody(required = false) Map<String, String> payload,
            @AuthenticationPrincipal UserPrincipal principal) {
        String industry = payload != null ? payload.get("industry") : null;
        String country = payload != null ? payload.get("country") : "India";

        periodService.initializeDefaultFinancialYear(orgId, country);
        List<ChartOfAccountResponse> accounts = coaService.initializeForOrganization(
                orgId, industry, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(accounts);
    }

    // 2. Chart of Accounts
    @GetMapping("/accounts")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<ChartOfAccountResponse>> getAccounts(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(coaService.getAccounts(orgId));
    }

    @GetMapping("/accounts/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ChartOfAccountResponse> getAccount(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(coaService.getAccountById(orgId, accountId));
    }

    @PostMapping("/accounts")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ChartOfAccountResponse> createAccount(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody ChartOfAccountRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ChartOfAccountResponse resp = coaService.createAccount(orgId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(resp);
    }

    @PutMapping("/accounts/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ChartOfAccountResponse> updateAccount(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody ChartOfAccountRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ChartOfAccountResponse resp = coaService.updateAccount(orgId, accountId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(resp);
    }

    @DeleteMapping("/accounts/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Void> deleteAccount(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        coaService.deleteAccount(orgId, accountId, principal.getId(), principal.getUsername());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/accounts/{id}/deactivate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Void> deactivateAccount(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        coaService.deactivateAccount(orgId, accountId, principal.getId(), principal.getUsername());
        return ResponseEntity.noContent().build();
    }

    // 3. Financial Years & Periods
    @GetMapping("/financial-years")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<FinancialYearResponse>> getFinancialYears(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(periodService.getFinancialYears(orgId));
    }

    @PostMapping("/financial-years")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<FinancialYearResponse> createFinancialYear(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody FinancialYearRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        FinancialYearResponse resp = periodService.createFinancialYear(orgId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(resp);
    }

    @PutMapping("/financial-years/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<FinancialYearResponse> updateFinancialYear(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID fyId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody FinancialYearRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        FinancialYearResponse resp = periodService.updateFinancialYear(orgId, fyId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(resp);
    }

    @GetMapping("/financial-years/{id}/closing-readiness")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<FinancialYearClosingReadinessResponse> getFinancialYearClosingReadiness(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID fyId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(fyClosingService.getClosingReadiness(
                orgId, fyId, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/financial-years/{id}/closing-preview")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<FinancialYearClosingPreviewResponse> getFinancialYearClosingPreview(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID fyId,
            @RequestParam(value = "retainedEarningsAccountId", required = false) UUID retainedEarningsAccountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(fyClosingService.getClosingPreview(
                orgId, fyId, retainedEarningsAccountId));
    }

    @PostMapping("/financial-years/{id}/close")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<FinancialYearCloseResponse> closeFinancialYear(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID fyId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody FinancialYearCloseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(fyClosingService.closeFinancialYear(
                orgId, fyId, request, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/financial-years/{id}/closing-summary")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<FinancialYearCloseResponse> getFinancialYearClosingSummary(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID fyId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(fyClosingService.getClosingSummary(orgId, fyId));
    }

    @GetMapping("/periods")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<AccountingPeriodResponse>> getPeriods(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(periodService.getPeriods(orgId, financialYearId));
    }

    @PostMapping("/periods")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<AccountingPeriodResponse> createPeriod(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody AccountingPeriodRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AccountingPeriodResponse resp = periodService.createPeriod(orgId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/periods/{id}/close")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Void> closePeriod(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID periodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        periodService.closePeriod(orgId, periodId, principal.getId(), principal.getUsername());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/periods/{id}/reopen")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Void> reopenPeriod(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID periodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody(required = false) PeriodReopenRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String reason = request != null ? request.getReason() : null;
        periodService.reopenPeriod(orgId, periodId, reason, principal.getId(), principal.getUsername());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/periods/{id}/reopen-logs")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<PeriodReopenLogResponse>> getPeriodReopenLogs(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID periodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(periodService.getReopenLogs(orgId, periodId));
    }

    // 4. Journal Entries
    @GetMapping("/journal-entries")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<JournalEntryResponse>> getJournalEntries(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "status", required = false) JournalEntryStatus status,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(doubleEntryEngine.getJournalEntries(orgId, status, startDate, endDate));
    }

    @GetMapping("/journal-entries/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<JournalEntryResponse> getJournalEntry(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID entryId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(doubleEntryEngine.getJournalEntryById(orgId, entryId));
    }

    @PostMapping("/journal-entries")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<JournalEntryResponse> createJournalEntry(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody JournalEntryRequest request,
            Authentication authentication,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (request.isAutoPost() && !orgSecurity.hasRole(authentication, orgId, xOrgId, "OWNER", "ADMIN")) {
            throw new AccessDeniedException("Only OWNER and ADMIN can post journal entries. Save as draft instead.");
        }
        JournalEntryResponse resp = doubleEntryEngine.createJournalEntry(orgId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(resp);
    }

    @PutMapping("/journal-entries/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<JournalEntryResponse> updateDraftJournalEntry(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID entryId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody JournalEntryRequest request,
            Authentication authentication,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (request.isAutoPost() && !orgSecurity.hasRole(authentication, orgId, xOrgId, "OWNER", "ADMIN")) {
            throw new AccessDeniedException("Only OWNER and ADMIN can post journal entries. Save as draft instead.");
        }
        JournalEntryResponse resp = doubleEntryEngine.updateDraftJournalEntry(orgId, entryId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(resp);
    }

    @DeleteMapping("/journal-entries/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<Void> deleteDraftJournalEntry(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID entryId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        doubleEntryEngine.deleteDraftJournalEntry(orgId, entryId, principal.getId(), principal.getUsername());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/journal-entries/{id}/validate")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<JournalValidationResult> validateDraftJournalEntry(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID entryId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        JournalValidationResult result = doubleEntryEngine.validateDraft(orgId, entryId);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/journal-entries/validate")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<JournalValidationResult> validateJournalEntryRequest(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody JournalEntryRequest request) {
        JournalValidationResult result = doubleEntryEngine.validateRequest(orgId, request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/journal-entries/{id}/post")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<JournalEntryResponse> postJournalEntry(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID entryId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        JournalEntryResponse resp = doubleEntryEngine.postJournalEntry(orgId, entryId, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/journal-entries/{id}/reverse")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<JournalEntryResponse> reverseJournalEntry(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID entryId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody(required = false) Map<String, String> payload,
            @AuthenticationPrincipal UserPrincipal principal) {
        String reason = payload != null ? payload.get("reason") : "Error correction";
        java.time.LocalDate reversalDate = null;
        if (payload != null && payload.get("reversalDate") != null && !payload.get("reversalDate").isBlank()) {
            reversalDate = java.time.LocalDate.parse(payload.get("reversalDate").trim());
        }
        JournalEntryResponse resp = reversalDate != null
                ? doubleEntryEngine.reverseJournalEntry(orgId, entryId, reason, reversalDate, principal.getId(), principal.getUsername())
                : doubleEntryEngine.reverseJournalEntry(orgId, entryId, reason, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(resp);
    }

    // 5. Vouchers
    @GetMapping("/vouchers")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<VoucherResponse>> getVouchers(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "type", required = false) VoucherType type,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "search", required = false) String search) {
        return ResponseEntity.ok(voucherService.getVouchers(orgId, type, status, startDate, endDate, search));
    }

    @GetMapping("/vouchers/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<VoucherResponse> getVoucher(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID voucherId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(voucherService.getVoucherById(orgId, voucherId));
    }

    @PostMapping("/vouchers")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<VoucherResponse> createVoucher(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody VoucherRequest request,
            Authentication authentication,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (request.isAutoPost() && !orgSecurity.hasRole(authentication, orgId, xOrgId, "OWNER", "ADMIN")) {
            throw new AccessDeniedException("Only OWNER and ADMIN can post vouchers. Save as draft instead.");
        }
        VoucherResponse resp = voucherService.createVoucher(orgId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(resp);
    }

    @PutMapping("/vouchers/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<VoucherResponse> updateDraftVoucher(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID voucherId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody VoucherRequest request,
            Authentication authentication,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (request.isAutoPost() && !orgSecurity.hasRole(authentication, orgId, xOrgId, "OWNER", "ADMIN")) {
            throw new AccessDeniedException("Only OWNER and ADMIN can post vouchers. Save as draft instead.");
        }
        VoucherResponse resp = voucherService.updateDraftVoucher(orgId, voucherId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(resp);
    }

    @DeleteMapping("/vouchers/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<Void> deleteDraftVoucher(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID voucherId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        voucherService.deleteDraftVoucher(orgId, voucherId, principal.getId(), principal.getUsername());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/vouchers/{id}/validate")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<VoucherValidationResult> validateDraftVoucher(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID voucherId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        VoucherValidationResult result = voucherService.validateDraft(orgId, voucherId);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/vouchers/validate")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<VoucherValidationResult> validateVoucherRequest(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody VoucherRequest request) {
        VoucherValidationResult result = voucherService.validateRequest(orgId, request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/vouchers/{id}/post")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<VoucherResponse> postVoucher(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID voucherId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        VoucherResponse resp = voucherService.postVoucher(orgId, voucherId, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/vouchers/{id}/reverse")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<VoucherResponse> reverseVoucher(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID voucherId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody(required = false) Map<String, String> payload,
            @AuthenticationPrincipal UserPrincipal principal) {
        String reason = payload != null ? payload.get("reason") : "Error correction";
        VoucherResponse resp = voucherService.reverseVoucher(orgId, voucherId, reason, principal.getId(), principal.getUsername());
        return ResponseEntity.ok(resp);
    }

    // 6. Reports & Dashboard
    @GetMapping("/reports/general-ledger/{accountId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<GeneralLedgerResponse> getGeneralLedger(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "search", required = false) String search) {
        return ResponseEntity.ok(reportService.getGeneralLedger(orgId, accountId, startDate, endDate, search));
    }

    @GetMapping("/reports/trial-balance")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<TrialBalanceResponse> getTrialBalance(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "accountingPeriodId", required = false) UUID accountingPeriodId,
            @RequestParam(value = "includeZeroBalances", defaultValue = "false") boolean includeZeroBalances) {
        LocalDate effectiveEnd = endDate != null ? endDate : asOfDate;
        if (startDate == null && financialYearId == null && accountingPeriodId == null && !includeZeroBalances) {
            return ResponseEntity.ok(reportService.getTrialBalance(orgId, effectiveEnd));
        }
        return ResponseEntity.ok(reportService.getTrialBalance(orgId, startDate, effectiveEnd, financialYearId, accountingPeriodId, includeZeroBalances));
    }

    @GetMapping("/reports/profit-loss")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ProfitLossResponse> getProfitLoss(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "accountingPeriodId", required = false) UUID accountingPeriodId,
            @RequestParam(value = "comparisonStartDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonStartDate,
            @RequestParam(value = "comparisonEndDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonEndDate) {
        return ResponseEntity.ok(reportService.getProfitAndLoss(orgId, startDate, endDate, financialYearId, accountingPeriodId, comparisonStartDate, comparisonEndDate));
    }

    @GetMapping("/reports/balance-sheet")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<BalanceSheetResponse> getBalanceSheet(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "accountingPeriodId", required = false) UUID accountingPeriodId) {
        return ResponseEntity.ok(reportService.getBalanceSheet(orgId, asOfDate, financialYearId, accountingPeriodId));
    }

    @GetMapping("/reports/cash-flow")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<CashFlowResponse> getCashFlow(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "accountingPeriodId", required = false) UUID accountingPeriodId) {
        return ResponseEntity.ok(reportService.getCashFlowStatement(orgId, startDate, endDate, financialYearId, accountingPeriodId));
    }

    @GetMapping("/dashboard")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<AccountingDashboardSummary> getDashboardSummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "accountingPeriodId", required = false) UUID accountingPeriodId) {
        if (startDate == null && endDate == null && financialYearId == null && accountingPeriodId == null) {
            return ResponseEntity.ok(reportService.getDashboardSummary(orgId));
        }
        return ResponseEntity.ok(reportService.getDashboardSummary(orgId, startDate, endDate, financialYearId, accountingPeriodId));
    }

    // 7. Customers & Suppliers
    @GetMapping("/customers")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<?> getCustomers(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "isActive", required = false) Boolean isActive,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        if (page != null || size != null) {
            int p = page != null ? page : 0;
            int s = size != null ? size : 20;
            return ResponseEntity.ok(customerSupplierService.getCustomersPaginated(orgId, search, isActive, p, s));
        }
        return ResponseEntity.ok(customerSupplierService.getCustomers(orgId));
    }

    @GetMapping("/customers/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<CustomerResponse> getCustomer(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID customerId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(customerSupplierService.getCustomerById(orgId, customerId));
    }

    @GetMapping("/customers/{id}/ledger")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PartyLedgerResponse> getCustomerLedger(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID customerId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(customerSupplierService.getCustomerLedger(orgId, customerId, startDate, endDate));
    }

    @RequestMapping(value = "/customers/{id}/status", method = {RequestMethod.PATCH, RequestMethod.POST})
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<CustomerResponse> toggleCustomerStatus(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID customerId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam("active") boolean active,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(customerSupplierService.toggleCustomerActive(orgId, customerId, active, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/customers")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<CustomerResponse> createCustomer(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody CustomerRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(customerSupplierService.createCustomer(orgId, request, principal.getId(), principal.getUsername()));
    }

    @PutMapping("/customers/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<CustomerResponse> updateCustomer(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID customerId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody CustomerRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(customerSupplierService.updateCustomer(orgId, customerId, request, principal.getId(), principal.getUsername()));
    }

    @DeleteMapping("/customers/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Void> deleteCustomer(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID customerId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        customerSupplierService.deleteCustomer(orgId, customerId, principal.getId(), principal.getUsername());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/suppliers")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<?> getSuppliers(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "isActive", required = false) Boolean isActive,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        if (page != null || size != null) {
            int p = page != null ? page : 0;
            int s = size != null ? size : 20;
            return ResponseEntity.ok(customerSupplierService.getSuppliersPaginated(orgId, search, isActive, p, s));
        }
        return ResponseEntity.ok(customerSupplierService.getSuppliers(orgId));
    }

    @GetMapping("/suppliers/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<SupplierResponse> getSupplier(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID supplierId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(customerSupplierService.getSupplierById(orgId, supplierId));
    }

    @GetMapping("/suppliers/{id}/ledger")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PartyLedgerResponse> getSupplierLedger(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID supplierId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(customerSupplierService.getSupplierLedger(orgId, supplierId, startDate, endDate));
    }

    @RequestMapping(value = "/suppliers/{id}/status", method = {RequestMethod.PATCH, RequestMethod.POST})
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<SupplierResponse> toggleSupplierStatus(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID supplierId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam("active") boolean active,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(customerSupplierService.toggleSupplierActive(orgId, supplierId, active, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/suppliers")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<SupplierResponse> createSupplier(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody SupplierRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(customerSupplierService.createSupplier(orgId, request, principal.getId(), principal.getUsername()));
    }

    @PutMapping("/suppliers/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<SupplierResponse> updateSupplier(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID supplierId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody SupplierRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(customerSupplierService.updateSupplier(orgId, supplierId, request, principal.getId(), principal.getUsername()));
    }

    @DeleteMapping("/suppliers/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Void> deleteSupplier(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID supplierId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        customerSupplierService.deleteSupplier(orgId, supplierId, principal.getId(), principal.getUsername());
        return ResponseEntity.noContent().build();
    }
}

