package com.virtualca.dto.accounting.arap;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ArApStatementLineDto(
        UUID referenceId,
        LocalDate transactionDate,
        String entryType,
        String referenceNumber,
        String description,
        BigDecimal debitAmount,
        BigDecimal creditAmount,
        BigDecimal runningBalance
) {}
