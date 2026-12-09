package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.banking.BankAccountCreateRequest;
import com.virtualca.dto.accounting.banking.BankAccountResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.BankAccountRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.JournalEntryLineRepository;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BankAccountServiceTest {

    @Mock private BankAccountRepository bankAccountRepository;
    @Mock private ChartOfAccountRepository accountRepository;
    @Mock private JournalEntryLineRepository journalLineRepository;
    @Mock private AuditLogService auditLogService;

    private BankAccountService service;
    private UUID orgId;
    private UUID userId;
    private UUID bankLedgerId;
    private ChartOfAccount bankLedger;

    @BeforeEach
    void setUp() {
        service = new BankAccountService(bankAccountRepository, accountRepository, journalLineRepository, auditLogService);
        orgId = UUID.randomUUID();
        userId = UUID.randomUUID();
        bankLedgerId = UUID.randomUUID();
        bankLedger = ChartOfAccount.builder()
                .id(bankLedgerId)
                .organizationId(orgId)
                .accountCode("1020")
                .accountName("HDFC Current")
                .accountType(AccountType.ASSET)
                .accountSubtype("BANK")
                .normalBalance(NormalBalance.DEBIT)
                .openingBalance(new BigDecimal("1000.0000"))
                .isActive(true)
                .build();
    }

    @Test
    void createBankAccount_masksNumberNormalizesIfscAndComputesBookBalance() {
        when(accountRepository.findById(bankLedgerId)).thenReturn(Optional.of(bankLedger));
        when(bankAccountRepository.existsByOrganizationIdAndLedgerAccountId(orgId, bankLedgerId)).thenReturn(false);

        UUID savedId = UUID.randomUUID();
        when(bankAccountRepository.saveAndFlush(any(BankAccount.class))).thenAnswer(inv -> {
            BankAccount b = inv.getArgument(0);
            b.setId(savedId);
            return b;
        });
        when(bankAccountRepository.findByIdAndOrganizationId(savedId, orgId)).thenAnswer(inv -> {
            BankAccount b = new BankAccount();
            b.setId(savedId);
            b.setOrganizationId(orgId);
            b.setLedgerAccountId(bankLedgerId);
            b.setAccountHolderName("Acme Pvt Ltd");
            b.setBankName("HDFC Bank");
            b.setAccountNumberLast4("5678");
            b.setAccountNumberMasked("XXXXXXXXXX5678");
            b.setIfscCode("HDFC0001234");
            b.setAccountType(BankAccountType.CURRENT);
            b.setCurrency("INR");
            b.setOpeningBalance(new BigDecimal("1000.0000"));
            b.setDefault(true);
            b.setActive(true);
            return Optional.of(b);
        });
        when(journalLineRepository.sumPostedNetBalancesByAccountIds(eq(orgId), any()))
                .thenReturn(List.<Object[]>of(new Object[]{bankLedgerId, new BigDecimal("500.0000")}));

        BankAccountCreateRequest req = new BankAccountCreateRequest();
        req.setLedgerAccountId(bankLedgerId);
        req.setAccountHolderName("Acme Pvt Ltd");
        req.setBankName("HDFC Bank");
        req.setAccountNumber("50200012345678");
        req.setIfscCode("hdfc0001234");
        req.setOpeningBalance(new BigDecimal("1000.00"));
        req.setDefault(true);

        BankAccountResponse resp = service.createBankAccount(orgId, req, userId, "owner@test.com");
        assertEquals("5678", resp.accountNumberLast4());
        assertEquals("XXXXXXXXXX5678", resp.accountNumberMasked());
        assertEquals("HDFC0001234", resp.ifscCode());
        assertEquals(0, new BigDecimal("1500.0000").compareTo(resp.bookBalance()));
        verify(bankAccountRepository).clearDefaultForOrganization(orgId);
        verify(auditLogService).logEvent(eq(orgId), eq(userId), eq("owner@test.com"), eq("BANK_ACCOUNT_CREATED"), any());
    }

    @Test
    void createBankAccount_rejectsNonBankLedgerDuplicateLinkInvalidIfscAndCrossOrg() {
        ChartOfAccount cashAcc = ChartOfAccount.builder()
                .id(bankLedgerId).organizationId(orgId).accountCode("1010").accountName("Cash")
                .accountType(AccountType.ASSET).accountSubtype("CASH").normalBalance(NormalBalance.DEBIT).isActive(true).build();
        when(accountRepository.findById(bankLedgerId)).thenReturn(Optional.of(cashAcc));

        BankAccountCreateRequest req = new BankAccountCreateRequest();
        req.setLedgerAccountId(bankLedgerId);
        req.setAccountHolderName("Acme");
        req.setBankName("HDFC");
        req.setAccountNumber("12345678");

        assertThrows(IllegalArgumentException.class, () -> service.createBankAccount(orgId, req, userId, "a@b.com"));

        when(accountRepository.findById(bankLedgerId)).thenReturn(Optional.of(bankLedger));
        when(bankAccountRepository.existsByOrganizationIdAndLedgerAccountId(orgId, bankLedgerId)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.createBankAccount(orgId, req, userId, "a@b.com"));

        when(bankAccountRepository.existsByOrganizationIdAndLedgerAccountId(orgId, bankLedgerId)).thenReturn(false);
        req.setIfscCode("BADIFSC");
        assertThrows(IllegalArgumentException.class, () -> service.createBankAccount(orgId, req, userId, "a@b.com"));

        ChartOfAccount foreign = ChartOfAccount.builder()
                .id(bankLedgerId).organizationId(UUID.randomUUID()).accountCode("1020").accountName("Foreign")
                .accountType(AccountType.ASSET).accountSubtype("BANK").normalBalance(NormalBalance.DEBIT).isActive(true).build();
        when(accountRepository.findById(bankLedgerId)).thenReturn(Optional.of(foreign));
        req.setIfscCode("HDFC0001234");
        assertThrows(ResourceNotFoundException.class, () -> service.createBankAccount(orgId, req, userId, "a@b.com"));
    }

    @Test
    void setDefault_rejectsInactiveBankAccount() {
        UUID id = UUID.randomUUID();
        BankAccount inactive = new BankAccount();
        inactive.setId(id);
        inactive.setOrganizationId(orgId);
        inactive.setActive(false);
        when(bankAccountRepository.findByIdAndOrganizationIdForUpdate(id, orgId)).thenReturn(Optional.of(inactive));

        assertThrows(IllegalStateException.class, () -> service.setDefault(orgId, id, userId, "a@b.com"));
    }
}
