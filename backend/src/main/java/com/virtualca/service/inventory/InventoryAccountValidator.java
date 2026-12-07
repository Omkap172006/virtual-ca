package com.virtualca.service.inventory;

import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Component
public class InventoryAccountValidator {

    private final ChartOfAccountRepository accountRepository;

    public InventoryAccountValidator(ChartOfAccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    public void validateAccount(UUID organizationId, UUID accountId, String label, Set<AccountType> allowedTypes) {
        if (accountId == null) {
            return;
        }
        ChartOfAccount account = accountRepository.findById(accountId)
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .orElseThrow(() -> new IllegalArgumentException(
                        label + " account does not exist in this organization"));

        if (!account.isActive()) {
            throw new IllegalArgumentException(label + " account is inactive");
        }
        if (allowedTypes != null && !allowedTypes.contains(account.getAccountType())) {
            throw new IllegalArgumentException(
                    label + " account must have type " + allowedTypes + ", found " + account.getAccountType());
        }
    }

    public static Set<AccountType> assetOnly() {
        return EnumSet.of(AccountType.ASSET);
    }

    public static Set<AccountType> expenseOnly() {
        return EnumSet.of(AccountType.EXPENSE);
    }

    public static Set<AccountType> revenueOnly() {
        return EnumSet.of(AccountType.REVENUE);
    }

    public static Set<AccountType> purchaseAllowed() {
        return EnumSet.of(AccountType.EXPENSE, AccountType.ASSET);
    }

    public static Set<AccountType> adjustmentAllowed() {
        return EnumSet.of(AccountType.EXPENSE, AccountType.REVENUE);
    }

    public static Set<AccountType> equityOnly() {
        return EnumSet.of(AccountType.EQUITY);
    }
}
