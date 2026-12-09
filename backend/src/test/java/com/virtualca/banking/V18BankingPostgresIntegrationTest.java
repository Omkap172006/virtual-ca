package com.virtualca.banking;

import com.virtualca.dto.accounting.banking.BankAccountCreateRequest;
import com.virtualca.dto.accounting.banking.BankAccountResponse;
import com.virtualca.dto.accounting.banking.BankAccountUpdateRequest;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.accounting.BankAccountService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Disposable PostgreSQL 17 integration test for Stage 10A Bank Account Foundation (V18).
 */
class V18BankingPostgresIntegrationTest {

    @Test
    void v18BankAccountLifecycleConstraintsAndBookBalance_verifiedOnRealPostgres() {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 10A test");
        String dbUser = System.getenv("TEST_POSTGRES_USER") != null ? System.getenv("TEST_POSTGRES_USER") : "postgres";
        String dbPass = System.getenv("TEST_POSTGRES_PASSWORD") != null ? System.getenv("TEST_POSTGRES_PASSWORD") : "postgres";

        Flyway.configure().dataSource(jdbcUrl, dbUser, dbPass).locations("classpath:db/migration").load().migrate();

        try (ConfigurableApplicationContext ctx = SpringApplication.run(
                com.virtualca.VirtualCaApplication.class,
                "--server.port=0",
                "--spring.datasource.url=" + jdbcUrl,
                "--spring.datasource.username=" + dbUser,
                "--spring.datasource.password=" + dbPass,
                "--spring.jpa.hibernate.ddl-auto=validate")) {

            OrganizationRepository orgRepo = ctx.getBean(OrganizationRepository.class);
            ChartOfAccountRepository coaRepo = ctx.getBean(ChartOfAccountRepository.class);
            FinancialYearRepository fyRepo = ctx.getBean(FinancialYearRepository.class);
            AccountingPeriodRepository periodRepo = ctx.getBean(AccountingPeriodRepository.class);
            JournalEntryRepository jeRepo = ctx.getBean(JournalEntryRepository.class);
            BankAccountRepository bankRepo = ctx.getBean(BankAccountRepository.class);
            BankAccountService bankService = ctx.getBean(BankAccountService.class);

            Organization orgA = createOrg(orgRepo, "10A Org A");
            Organization orgB = createOrg(orgRepo, "10A Org B");

            ChartOfAccount bankCoaA = coaRepo.saveAndFlush(ChartOfAccount.builder()
                    .organizationId(orgA.getId()).accountCode("1021").accountName("ICICI Bank")
                    .accountType(AccountType.ASSET).accountSubtype("BANK").normalBalance(NormalBalance.DEBIT)
                    .openingBalance(new BigDecimal("2500.0000")).isActive(true).build());
            ChartOfAccount bankCoaA2 = coaRepo.saveAndFlush(ChartOfAccount.builder()
                    .organizationId(orgA.getId()).accountCode("1022").accountName("SBI Bank")
                    .accountType(AccountType.ASSET).accountSubtype("BANK").normalBalance(NormalBalance.DEBIT)
                    .openingBalance(BigDecimal.ZERO).isActive(true).build());
            ChartOfAccount bankCoaB = coaRepo.saveAndFlush(ChartOfAccount.builder()
                    .organizationId(orgB.getId()).accountCode("1021").accountName("OrgB Bank")
                    .accountType(AccountType.ASSET).accountSubtype("BANK").normalBalance(NormalBalance.DEBIT)
                    .openingBalance(BigDecimal.ZERO).isActive(true).build());

            // Post a journal entry debiting bankCoaA by 1500 -> bookBalance = 2500 + 1500 = 4000.0000
            FinancialYear fy = new FinancialYear();
            fy.setOrganizationId(orgA.getId());
            fy.setName("FY-10A");
            fy.setStartDate(LocalDate.of(2026, 4, 1));
            fy.setEndDate(LocalDate.of(2027, 3, 31));
            fy = fyRepo.saveAndFlush(fy);

            AccountingPeriod period = new AccountingPeriod();
            period.setOrganizationId(orgA.getId());
            period.setFinancialYearId(fy.getId());
            period.setPeriodNumber(1);
            period.setPeriodName("P1");
            period.setStartDate(LocalDate.of(2026, 4, 1));
            period.setEndDate(LocalDate.of(2027, 3, 31));
            period.setClosed(false);
            period = periodRepo.saveAndFlush(period);

            JournalEntry je = new JournalEntry();
            je.setOrganizationId(orgA.getId());
            je.setEntryNumber("JE-10A-1");
            je.setEntryDate(LocalDate.of(2026, 6, 1));
            je.setFinancialYearId(fy.getId());
            je.setFinancialPeriodId(period.getId());
            je.setStatus(JournalEntryStatus.POSTED);
            je.setTotalDebit(new BigDecimal("1500.0000"));
            je.setTotalCredit(new BigDecimal("1500.0000"));
            JournalEntryLine line = new JournalEntryLine();
            line.setAccountId(bankCoaA.getId());
            line.setLineNumber(1);
            line.setDebitAmount(new BigDecimal("1500.0000"));
            line.setCreditAmount(BigDecimal.ZERO);
            je.addLine(line);
            jeRepo.saveAndFlush(je);

            BankAccountCreateRequest req1 = new BankAccountCreateRequest();
            req1.setLedgerAccountId(bankCoaA.getId());
            req1.setAccountHolderName("Org A Pvt Ltd");
            req1.setBankName("ICICI Bank");
            req1.setAccountNumber("001122334455");
            req1.setIfscCode("icic0000011");
            req1.setOpeningBalance(new BigDecimal("2500.0000"));
            req1.setDefault(true);

            BankAccountResponse b1 = bankService.createBankAccount(orgA.getId(), req1, null, "10a@test.com");
            assertEquals("4455", b1.accountNumberLast4());
            assertEquals("XXXXXXXX4455", b1.accountNumberMasked());
            assertEquals("ICIC0000011", b1.ifscCode());
            assertEquals(0, new BigDecimal("4000.0000").compareTo(b1.bookBalance()));
            assertTrue(b1.isDefault());

            // Second account set as default -> clears default on b1
            BankAccountCreateRequest req2 = new BankAccountCreateRequest();
            req2.setLedgerAccountId(bankCoaA2.getId());
            req2.setAccountHolderName("Org A Pvt Ltd");
            req2.setBankName("SBI Bank");
            req2.setAccountNumber("99887766");
            req2.setDefault(true);
            BankAccountResponse b2 = bankService.createBankAccount(orgA.getId(), req2, null, "10a@test.com");
            assertTrue(b2.isDefault());
            assertFalse(bankService.getBankAccount(orgA.getId(), b1.id()).isDefault());

            // Update without accountNumber preserves masked number
            BankAccountUpdateRequest upd = new BankAccountUpdateRequest();
            upd.setLedgerAccountId(bankCoaA.getId());
            upd.setAccountHolderName("Org A Updated");
            upd.setBankName("ICICI Bank Main");
            upd.setIfscCode("ICIC0000011");
            upd.setDefault(false);
            BankAccountResponse b1Upd = bankService.updateBankAccount(orgA.getId(), b1.id(), upd, null, "10a@test.com");
            assertEquals("XXXXXXXX4455", b1Upd.accountNumberMasked());
            assertEquals("ICICI Bank Main", b1Upd.bankName());

            // DB Constraint test: cross-organization ledger FK fk_bank_account_coa_org must reject
            BankAccount crossOrg = new BankAccount();
            crossOrg.setOrganizationId(orgA.getId());
            crossOrg.setLedgerAccountId(bankCoaB.getId());
            crossOrg.setAccountHolderName("Bad");
            crossOrg.setBankName("Bad");
            crossOrg.setAccountNumberLast4("1234");
            crossOrg.setAccountNumberMasked("XXXX1234");
            assertThrows(DataIntegrityViolationException.class, () -> bankRepo.saveAndFlush(crossOrg));
        }
    }

    private static Organization createOrg(OrganizationRepository repo, String name) {
        Organization o = new Organization();
        o.setBusinessName(name);
        o.setBusinessCategory("Retail");
        o.setCountry("India");
        o.setInterfaceLanguage("en");
        o.setCurrency("INR");
        return repo.saveAndFlush(o);
    }
}
