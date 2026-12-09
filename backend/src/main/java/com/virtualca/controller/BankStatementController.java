package com.virtualca.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.banking.BankCsvColumnMapping;
import com.virtualca.dto.accounting.banking.BankStatementImportResponse;
import com.virtualca.dto.accounting.banking.BankStatementTransactionResponse;
import com.virtualca.model.accounting.BankTransactionDirection;
import com.virtualca.model.accounting.BankTransactionStatus;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.accounting.BankStatementService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounting/banking")
public class BankStatementController {

    private final BankStatementService statementService;
    private final ObjectMapper objectMapper;

    public BankStatementController(BankStatementService statementService, ObjectMapper objectMapper) {
        this.statementService = statementService;
        this.objectMapper = objectMapper;
    }

    @PostMapping(value = "/accounts/{accountId}/imports/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<BankStatementImportResponse> previewImport(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestPart("file") MultipartFile file,
            @RequestPart(value = "mapping", required = false) String mappingJson) {
        BankCsvColumnMapping mapping = parseMapping(mappingJson);
        return ResponseEntity.ok(statementService.previewImport(orgId, accountId, file, mapping));
    }

    @PostMapping(value = "/accounts/{accountId}/imports/commit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<BankStatementImportResponse> commitImport(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestPart("file") MultipartFile file,
            @RequestPart(value = "mapping", required = false) String mappingJson,
            @AuthenticationPrincipal UserPrincipal principal) {
        BankCsvColumnMapping mapping = parseMapping(mappingJson);
        BankStatementImportResponse res = statementService.commitImport(
                orgId, accountId, file, mapping, principal.getId(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(res);
    }

    @GetMapping("/accounts/{accountId}/imports")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<BankStatementImportResponse>> listImports(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(statementService.listImports(orgId, accountId, page, size));
    }

    @GetMapping("/imports/{importId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<BankStatementImportResponse> getImport(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("importId") UUID importId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(statementService.getImport(orgId, importId));
    }

    @GetMapping("/accounts/{accountId}/transactions")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<BankStatementTransactionResponse>> listTransactions(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "importBatchId", required = false) UUID importBatchId,
            @RequestParam(value = "direction", required = false) BankTransactionDirection direction,
            @RequestParam(value = "status", required = false) BankTransactionStatus status,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(statementService.listTransactions(
                orgId, accountId, importBatchId, direction, status, fromDate, toDate, search, page, size));
    }

    @GetMapping("/transactions/{transactionId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<BankStatementTransactionResponse> getTransaction(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("transactionId") UUID transactionId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(statementService.getTransaction(orgId, transactionId));
    }

    @GetMapping("/accounts/{accountId}/transactions/export")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportTransactions(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "importBatchId", required = false) UUID importBatchId,
            @RequestParam(value = "direction", required = false) BankTransactionDirection direction,
            @RequestParam(value = "status", required = false) BankTransactionStatus status,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "search", required = false) String search) {
        byte[] csv = statementService.exportTransactionsCsv(
                orgId, accountId, importBatchId, direction, status, fromDate, toDate, search);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"bank-transactions.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    private BankCsvColumnMapping parseMapping(String mappingJson) {
        if (mappingJson == null || mappingJson.isBlank()) {
            return new BankCsvColumnMapping();
        }
        try {
            return objectMapper.readValue(mappingJson, BankCsvColumnMapping.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid column mapping JSON");
        }
    }
}
