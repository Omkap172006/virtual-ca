package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.gst.GstCalculationResponse;
import com.virtualca.dto.gst.GstDocumentRequest;
import com.virtualca.dto.gst.GstDocumentResponse;
import com.virtualca.dto.gst.GstOriginalDocumentOption;
import com.virtualca.dto.gst.GstReturnableLineResponse;
import com.virtualca.model.gst.GstDocumentStatus;
import com.virtualca.model.gst.GstDocumentType;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.gst.GstDocumentService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/gst/documents")
public class GstDocumentController {

    private final GstDocumentService documentService;

    public GstDocumentController(GstDocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping("/calculate")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<GstCalculationResponse> calculatePreview(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstDocumentRequest request) {
        return ResponseEntity.ok(documentService.calculatePreview(orgId, request));
    }

    @GetMapping
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<GstDocumentResponse>> getDocuments(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "type", required = false) GstDocumentType type,
            @RequestParam(value = "status", required = false) GstDocumentStatus status,
            @RequestParam(value = "partyId", required = false) UUID partyId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "25") int size) {
        return ResponseEntity.ok(documentService.getDocuments(orgId, type, status, partyId, startDate, endDate, search, page, size));
    }

    @GetMapping("/eligible-originals")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<GstOriginalDocumentOption>> getEligibleOriginalDocuments(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam("documentType") GstDocumentType documentType,
            @RequestParam(value = "partyId", required = false) UUID partyId,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(documentService.getEligibleOriginalDocuments(orgId, documentType, partyId, search, page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<GstDocumentResponse> getDocumentById(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(documentService.getDocumentById(orgId, id));
    }

    @GetMapping("/{id}/returnable-lines")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<GstReturnableLineResponse>> getReturnableLines(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestParam(value = "excludeDocumentId", required = false) UUID excludeDocumentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(documentService.getReturnableLines(orgId, id, excludeDocumentId));
    }

    @PostMapping
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstDocumentResponse> createDocument(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstDocumentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(documentService.createDocument(orgId, request, principal.getId(), principal.getUsername()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstDocumentResponse> updateDraftDocument(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstDocumentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(documentService.updateDraftDocument(orgId, id, request, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstDocumentResponse> approveDocument(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(documentService.approveDocument(orgId, id, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/{id}/post")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstDocumentResponse> postDocument(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(documentService.postDocument(orgId, id, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/{id}/reverse")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstDocumentResponse> reverseDocument(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody(required = false) Map<String, String> payload,
            @AuthenticationPrincipal UserPrincipal principal) {
        String reason = payload != null ? payload.get("reason") : null;
        return ResponseEntity.ok(documentService.reverseDocument(orgId, id, reason, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstDocumentResponse> cancelDocument(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(documentService.cancelDocument(orgId, id, principal.getId(), principal.getUsername()));
    }
}
