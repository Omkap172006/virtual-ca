package com.virtualca.dto.accounting.banking;

import com.virtualca.model.accounting.BankTransactionDirection;
import com.virtualca.model.accounting.BankTransactionStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record BankStatementTransactionResponse(
        UUID id,
        UUID organizationId,
        UUID bankAccountId,
        String bankName,
        String accountNumberMasked,
        UUID importBatchId,
        int rowNumber,
        LocalDate transactionDate,
        LocalDate valueDate,
        String description,
        String referenceNumber,
        BankTransactionDirection direction,
        BigDecimal amount,
        BigDecimal runningBalance,
        BigDecimal matchedAmount,
        BankTransactionStatus status,
        OffsetDateTime createdAt
) {}
