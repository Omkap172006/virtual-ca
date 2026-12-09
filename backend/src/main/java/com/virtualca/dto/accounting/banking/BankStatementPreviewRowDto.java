package com.virtualca.dto.accounting.banking;

import com.virtualca.model.accounting.BankTransactionDirection;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BankStatementPreviewRowDto(
        int rowNumber,
        LocalDate transactionDate,
        LocalDate valueDate,
        String description,
        String referenceNumber,
        BankTransactionDirection direction,
        BigDecimal amount,
        BigDecimal runningBalance,
        String rowStatus,
        String message
) {}
