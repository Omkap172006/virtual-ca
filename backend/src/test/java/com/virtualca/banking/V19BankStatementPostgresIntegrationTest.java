package com.virtualca.banking;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.banking.BankAccountCreateRequest;
import com.virtualca.dto.accounting.banking.BankAccountResponse;
import com.virtualca.dto.accounting.banking.BankStatementImportResponse;
import com.virtualca.dto.accounting.banking.BankStatementTransactionResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.accounting.BankAccountService;
import com.virtualca.service.accounting.BankStatementService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Disposable PostgreSQL 17 integration test for Stage 10B Bank Statement CSV Import & Transaction Register (V19).
 */
class V19BankStatementPostgresIntegrationTest {

    @Test
    void v19CsvPreviewCommitDuplicatesConcurrencyFilteringAndExport_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 10B test");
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
            JournalEntryRepository jeRepo = ctx.getBean(JournalEntryRepository.class);
            AccountingVoucherRepository voucherRepo = ctx.getBean(AccountingVoucherRepository.class);
            BankAccountService bankService = ctx.getBean(BankAccountService.class);
            BankStatementService stmtService = ctx.getBean(BankStatementService.class);

            Organization orgA = createOrg(orgRepo, "10B Org A");
            Organization orgB = createOrg(orgRepo, "10B Org B");

            ChartOfAccount bankCoa = coaRepo.saveAndFlush(ChartOfAccount.builder()
                    .organizationId(orgA.getId()).accountCode("1020").accountName("HDFC 10B")
                    .accountType(AccountType.ASSET).accountSubtype("BANK").normalBalance(NormalBalance.DEBIT)
                    .openingBalance(new BigDecimal("1000.0000")).isActive(true).build());

            BankAccountCreateRequest bankReq = new BankAccountCreateRequest();
            bankReq.setLedgerAccountId(bankCoa.getId());
            bankReq.setAccountHolderName("10B Holder");
            bankReq.setBankName("HDFC Bank");
            bankReq.setAccountNumber("501000123456");
            bankReq.setOpeningBalance(new BigDecimal("1000.0000"));
            BankAccountResponse bank = bankService.createBankAccount(orgA.getId(), bankReq, null, "10b@test.com");

            long jeCountBefore = jeRepo.count();
            long voucherCountBefore = voucherRepo.count();

            String csv = """
                    Date,Description,Debit,Credit,Reference,Balance
                    2026-06-01,=CMD() Deposit,,2500.00,UTR-10B-1,3500.00
                    2026-06-02,+Bank Fee,50.00,,UTR-10B-2,3450.00
                    bad-date,Invalid Row,10.00,,UTR-BAD,
                    """;
            MockMultipartFile file = new MockMultipartFile("file", "hdfc_june.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

            // 1. Preview creates NO persisted rows
            BankStatementImportResponse prev = stmtService.previewImport(orgA.getId(), bank.id(), file, null);
            assertEquals(BankImportStatus.PREVIEWED, prev.status());
            assertEquals(2, prev.acceptedRows());
            assertEquals(1, prev.rejectedRows());
            assertEquals(0, stmtService.listTransactions(orgA.getId(), bank.id(), null, null, null, null, null, null, 0, 20).getTotalElements());

            // 2. Concurrent commit of the same CSV: both serialize cleanly on bank_account lock; total persisted rows must be exactly 2!
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            AtomicInteger totalAcceptedAcrossBoth = new AtomicInteger(0);
            Future<?> f1 = pool.submit(() -> {
                ready.countDown();
                start.await();
                BankStatementImportResponse r = stmtService.commitImport(
                        orgA.getId(), bank.id(),
                        new MockMultipartFile("file", "hdfc_june.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)),
                        null, null, "10b@test.com");
                totalAcceptedAcrossBoth.addAndGet(r.acceptedRows());
                return null;
            });
            Future<?> f2 = pool.submit(() -> {
                ready.countDown();
                start.await();
                BankStatementImportResponse r = stmtService.commitImport(
                        orgA.getId(), bank.id(),
                        new MockMultipartFile("file", "hdfc_june.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)),
                        null, null, "10b@test.com");
                totalAcceptedAcrossBoth.addAndGet(r.acceptedRows());
                return null;
            });
            ready.await();
            start.countDown();
            f1.get(15, TimeUnit.SECONDS);
            f2.get(15, TimeUnit.SECONDS);
            pool.shutdown();

            assertEquals(2, totalAcceptedAcrossBoth.get(), "Exactly 2 unique transactions may be accepted across concurrent commits");

            // 3. No GL journals or vouchers created, and bookBalance unchanged
            assertEquals(jeCountBefore, jeRepo.count());
            assertEquals(voucherCountBefore, voucherRepo.count());
            assertEquals(0, new BigDecimal("1000.0000").compareTo(bankService.getBankAccount(orgA.getId(), bank.id()).bookBalance()));

            // 4. Import history & cross-org rejection
            PaginatedResponse<BankStatementImportResponse> hist = stmtService.listImports(orgA.getId(), bank.id(), 0, 10);
            assertEquals(2, hist.getTotalElements());
            assertThrows(ResourceNotFoundException.class, () -> stmtService.listImports(orgB.getId(), bank.id(), 0, 10));

            // 5. Filtering & Search
            PaginatedResponse<BankStatementTransactionResponse> credits = stmtService.listTransactions(
                    orgA.getId(), bank.id(), null, BankTransactionDirection.CREDIT, null,
                    LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 1), "UTR-10B-1", 0, 10);
            assertEquals(1, credits.getTotalElements());
            assertEquals(BankTransactionStatus.UNMATCHED, credits.getContent().get(0).status());

            // 6. CSV export with formula-injection protection
            byte[] exported = stmtService.exportTransactionsCsv(orgA.getId(), bank.id(), null, null, null, null, null, null);
            String exportedCsv = new String(exported, StandardCharsets.UTF_8);
            assertTrue(exportedCsv.contains("'=CMD() Deposit"));
            assertTrue(exportedCsv.contains("'+Bank Fee"));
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
