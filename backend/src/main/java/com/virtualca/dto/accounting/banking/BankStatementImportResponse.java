package com.virtualca.dto.accounting.banking;

import com.virtualca.model.accounting.BankImportStatus;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record BankStatementImportResponse(
        UUID importId,
        UUID organizationId,
        UUID bankAccountId,
        String originalFilename,
        String sourceFormat,
        BankImportStatus status,
        int totalRows,
        int acceptedRows,
        int rejectedRows,
        int duplicateRows,
        LocalDate statementFromDate,
        LocalDate statementToDate,
        OffsetDateTime importedAt,
        List<String> detectedHeaders,
        List<BankStatementPreviewRowDto> rows
) {}
