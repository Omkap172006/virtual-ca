package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.fixedassets.*;
import com.virtualca.model.accounting.DisposalStatus;
import com.virtualca.model.accounting.DisposalType;
import com.virtualca.model.accounting.FixedAssetStatus;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.accounting.FixedAssetCategoryService;
import com.virtualca.service.accounting.FixedAssetDepreciationPostingService;
import com.virtualca.service.accounting.FixedAssetDepreciationScheduleService;
import com.virtualca.service.accounting.FixedAssetDisposalService;
import com.virtualca.service.accounting.FixedAssetService;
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
@RequestMapping("/api/accounting/fixed-assets")
public class FixedAssetController {

    private final FixedAssetCategoryService categoryService;
    private final FixedAssetService assetService;
    private final FixedAssetDepreciationScheduleService scheduleService;
    private final FixedAssetDepreciationPostingService postingService;
    private final FixedAssetDisposalService disposalService;

    public FixedAssetController(
            FixedAssetCategoryService categoryService,
            FixedAssetService assetService,
            FixedAssetDepreciationScheduleService scheduleService,
            FixedAssetDepreciationPostingService postingService,
            FixedAssetDisposalService disposalService) {
        this.categoryService = categoryService;
        this.assetService = assetService;
        this.scheduleService = scheduleService;
        this.postingService = postingService;
        this.disposalService = disposalService;
    }

    @GetMapping("/categories")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<FixedAssetCategoryResponse>> listCategories(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "activeOnly", defaultValue = "false") boolean activeOnly) {
        return ResponseEntity.ok(categoryService.listCategories(orgId, activeOnly));
    }

    @PostMapping("/categories")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<FixedAssetCategoryResponse> createCategory(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody FixedAssetCategoryRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        FixedAssetCategoryResponse created = categoryService.createCategory(
                orgId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<FixedAssetCategoryResponse> updateCategory(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody FixedAssetCategoryRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(categoryService.updateCategory(
                orgId, id, request, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/assets")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<FixedAssetResponse>> listAssets(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "categoryId", required = false) UUID categoryId,
            @RequestParam(value = "status", required = false) FixedAssetStatus status,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(assetService.listAssets(orgId, categoryId, status, search, page, size));
    }

    @GetMapping("/assets/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<FixedAssetResponse> getAsset(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(assetService.getAsset(orgId, id));
    }

    @PostMapping("/assets")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<FixedAssetResponse> createAsset(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody FixedAssetRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        FixedAssetResponse created = assetService.createAsset(
                orgId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/assets/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<FixedAssetResponse> updateAsset(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody FixedAssetRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(assetService.updateAsset(
                orgId, id, request, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/assets/{id}/capitalization-options")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<FixedAssetCapitalizationOptionsResponse> getCapitalizationOptions(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(assetService.getCapitalizationOptions(orgId, id));
    }

    @GetMapping("/assets/{id}/capitalization")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<FixedAssetCapitalizationResponse> getCapitalization(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(assetService.getCapitalization(orgId, id));
    }

    @PostMapping("/assets/{id}/capitalize")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<FixedAssetCapitalizationResponse> capitalizeAsset(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody FixedAssetCapitalizeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(assetService.capitalizeAsset(
                orgId, id, request, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/assets/{id}/schedule/generate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<DepreciationScheduleLineResponse>> generateSchedule(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody DepreciationScheduleGenerateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(scheduleService.generateSchedule(
                orgId, id, request, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/assets/{id}/schedule")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<DepreciationScheduleLineResponse>> getSchedule(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "includeSuperseded", defaultValue = "false") boolean includeSuperseded) {
        return ResponseEntity.ok(scheduleService.getSchedule(orgId, id, includeSuperseded));
    }

    @GetMapping("/assets/{id}/schedule/summary")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<DepreciationScheduleSummaryResponse> getScheduleSummary(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(scheduleService.getScheduleSummary(orgId, id));
    }

    @PostMapping("/depreciation/preview")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<DepreciationPostingPreviewResponse> previewDepreciationPosting(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody DepreciationPostRequest request) {
        return ResponseEntity.ok(postingService.previewPosting(orgId, request));
    }

    @PostMapping("/depreciation/post")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<DepreciationPostingResponse>> postDepreciation(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody DepreciationPostRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(postingService.postDepreciation(
                orgId, request, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/depreciation/postings")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<DepreciationPostingResponse>> getDepreciationPostings(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "assetId", required = false) UUID assetId) {
        return ResponseEntity.ok(postingService.getPostings(orgId, assetId));
    }

    @PostMapping("/depreciation/{scheduleLineId}/reverse")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<DepreciationPostingResponse> reverseDepreciationPosting(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("scheduleLineId") UUID scheduleLineId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody DepreciationReverseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(postingService.reverseDepreciationPosting(
                orgId, scheduleLineId, request != null ? request.getReason() : null,
                principal.getId(), principal.getUsername()));
    }

    @PostMapping("/assets/{id}/disposal/preview")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<FixedAssetDisposalPreviewResponse> previewDisposal(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody FixedAssetDisposalRequest request) {
        return ResponseEntity.ok(disposalService.previewDisposal(orgId, id, request));
    }

    @PostMapping("/assets/{id}/dispose")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<FixedAssetDisposalResponse> disposeAsset(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody FixedAssetDisposalRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(disposalService.disposeAsset(
                orgId, id, request, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/assets/{id}/disposals")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<FixedAssetDisposalResponse>> getAssetDisposals(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(disposalService.getAssetDisposals(orgId, id));
    }

    @GetMapping("/disposals")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<FixedAssetDisposalResponse>> listDisposals(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "disposalType", required = false) DisposalType disposalType,
            @RequestParam(value = "status", required = false) DisposalStatus status,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(disposalService.listDisposals(orgId, disposalType, status, fromDate, toDate, page, size));
    }

    @PostMapping("/disposals/{disposalId}/reverse")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<FixedAssetDisposalResponse> reverseDisposal(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("disposalId") UUID disposalId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody DepreciationReverseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(disposalService.reverseDisposal(
                orgId, disposalId, request != null ? request.getReason() : null,
                principal.getId(), principal.getUsername()));
    }
}
