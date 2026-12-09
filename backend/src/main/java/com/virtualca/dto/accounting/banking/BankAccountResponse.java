package com.virtualca.dto.accounting.banking;

import com.virtualca.model.accounting.BankAccountType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record BankAccountResponse(
        UUID id,
        UUID organizationId,
        UUID ledgerAccountId,
        String ledgerAccountCode,
        String ledgerAccountName,
        String accountHolderName,
        String bankName,
        String branchName,
        String accountNumberLast4,
        String accountNumberMasked,
        String ifscCode,
        BankAccountType accountType,
        String currency,
        BigDecimal openingBalance,
        LocalDate openingBalanceDate,
        BigDecimal bookBalance,
        boolean isDefault,
        boolean isActive,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}
