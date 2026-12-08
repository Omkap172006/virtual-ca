package com.virtualca.settlement;

import com.virtualca.dto.accounting.arap.ArApAllocationCreateRequest;
import com.virtualca.dto.accounting.arap.ArApAllocationResponse;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.*;
import com.virtualca.model.gst.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.*;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.service.accounting.ArApSettlementService;
import com.virtualca.service.accounting.VoucherService;
import com.virtualca.service.gst.GstDocumentService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Disposable PostgreSQL integration & concurrency test for Stage 9B AR/AP Settlement Engine.
 * Runs against TEST_POSTGRES_JDBC_URL when provided (disposable PostgreSQL 17 container).
 */
class ArApSettlementPostgresIntegrationTest {

    @Test
    void concurrentAllocationsAndReversalGuards_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL concurrency test");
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
            FinancialYearRepository fyRepo = ctx.getBean(FinancialYearRepository.class);
            AccountingPeriodRepository periodRepo = ctx.getBean(AccountingPeriodRepository.class);
            CustomerRepository custRepo = ctx.getBean(CustomerRepository.class);
            AccountingVoucherRepository voucherRepo = ctx.getBean(AccountingVoucherRepository.class);
            GstDocumentRepository docRepo = ctx.getBean(GstDocumentRepository.class);
            ArApAllocationRepository allocRepo = ctx.getBean(ArApAllocationRepository.class);
            ArApSettlementService settlementService = ctx.getBean(ArApSettlementService.class);

            Organization org = new Organization();
            org.setBusinessName("Conc Org");
            org.setBusinessCategory("Retail");
            org.setCountry("India");
            org.setInterfaceLanguage("en");
            org.setCurrency("INR");
            UUID orgId = orgRepo.saveAndFlush(org).getId();

            FinancialYear fy = new FinancialYear();
            fy.setOrganizationId(orgId);
            fy.setName("FY 2026-27");
            fy.setStartDate(LocalDate.of(2026, 4, 1));
            fy.setEndDate(LocalDate.of(2027, 3, 31));
            UUID fyId = fyRepo.saveAndFlush(fy).getId();

            AccountingPeriod period = new AccountingPeriod();
            period.setOrganizationId(orgId);
            period.setFinancialYearId(fyId);
            period.setPeriodNumber(1);
            period.setPeriodName("Apr 2026");
            period.setStartDate(LocalDate.of(2026, 4, 1));
            period.setEndDate(LocalDate.of(2026, 4, 30));
            period.setClosed(false);
            periodRepo.saveAndFlush(period);

            Customer cust = Customer.builder().organizationId(orgId).customerCode("C-1").name("Conc Cust").build();
            UUID custId = custRepo.saveAndFlush(cust).getId();

            AccountingVoucher receipt = new AccountingVoucher();
            receipt.setOrganizationId(orgId);
            receipt.setVoucherNumber("RV-CONC-1");
            receipt.setVoucherType(VoucherType.RECEIPT);
            receipt.setVoucherDate(LocalDate.of(2026, 4, 10));
            receipt.setCustomerId(custId);
            receipt.setAmount(new BigDecimal("1000.0000"));
            receipt.setStatus("POSTED");
            UUID recId = voucherRepo.saveAndFlush(receipt).getId();

            UUID invId = UUID.randomUUID();
            GstDocument inv = new GstDocument();
            inv.setId(invId);
            inv.setOrganizationId(orgId);
            inv.setDocumentType(GstDocumentType.SALES_INVOICE);
            inv.setDocumentNumber("INV-CONC-1");
            inv.setDocumentDate(LocalDate.of(2026, 4, 10));
            inv.setPartyType(GstPartyType.CUSTOMER);
            inv.setPartyId(custId);
            inv.setPartyName("Conc Cust");
            inv.setSupplierStateCode("27");
            inv.setPlaceOfSupplyStateCode("27");
            inv.setSupplyType(GstSupplyType.INTRA_STATE);
            inv.setStatus(GstDocumentStatus.POSTED);
            inv.setTaxableTotal(new BigDecimal("1000.0000"));
            inv.setGrandTotal(new BigDecimal("1000.0000"));
            inv.setOutstandingAmount(new BigDecimal("1000.0000"));
            docRepo.saveAndFlush(inv);

            // 5 concurrent threads each try to allocate 600 from a 1000 receipt/invoice -> ONLY 1 must succeed!
            int threads = 5;
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch start = new CountDownLatch(1);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);
            List<Future<?>> futures = new ArrayList<>();

            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        ArApAllocationCreateRequest req = new ArApAllocationCreateRequest();
                        req.setPartyType(ArApPartyType.CUSTOMER);
                        req.setPartyId(custId);
                        req.setSourceType(ArApAllocationSourceType.VOUCHER);
                        req.setSourceId(recId);
                        req.setTargetDocumentId(invId);
                        req.setAllocatedAmount(new BigDecimal("600.0000"));
                        req.setAllocationDate(LocalDate.of(2026, 4, 15));
                        settlementService.createManualAllocation(orgId, req, null, "conc@test.com");
                        successCount.incrementAndGet();
                    } catch (Exception ex) {
                        failCount.incrementAndGet();
                    }
                    return null;
                }));
            }
            ready.await();
            start.countDown();
            for (Future<?> f : futures) f.get(15, TimeUnit.SECONDS);
            pool.shutdown();

            assertEquals(1, successCount.get(), "Exactly 1 concurrent 600-allocation should succeed");
            assertEquals(4, failCount.get(), "Remaining 4 concurrent 600-allocations must be rejected");

            GstDocument reloadedInv = docRepo.findByIdAndOrganizationId(invId, orgId).orElseThrow();
            AccountingVoucher reloadedRec = voucherRepo.findById(recId).orElseThrow();
            assertEquals(0, new BigDecimal("600.0000").compareTo(reloadedInv.getPaidAmount()));
            assertEquals(0, new BigDecimal("400.0000").compareTo(reloadedInv.getOutstandingAmount()));
            assertEquals(GstSettlementStatus.PARTIAL, reloadedInv.getSettlementStatus());
            assertEquals(0, new BigDecimal("600.0000").compareTo(reloadedRec.getAllocatedAmount()));

            // Reverse allocation -> restores 1000.0000 outstanding and 0.0000 allocated
            ArApAllocation activeAlloc = allocRepo.findByOrganizationIdAndTargetGstDocumentIdAndStatus(
                    orgId, invId, ArApAllocationStatus.ACTIVE).get(0);
            ArApAllocationResponse rev = settlementService.reverseAllocation(
                    orgId, activeAlloc.getId(), "Rollback test", LocalDate.of(2026, 4, 16), null, "conc@test.com");
            assertEquals(ArApAllocationStatus.REVERSED, rev.status());
            assertEquals(0, new BigDecimal("1000.0000").compareTo(
                    docRepo.findByIdAndOrganizationId(invId, orgId).orElseThrow().getOutstandingAmount()));
            assertEquals(0, BigDecimal.ZERO.compareTo(voucherRepo.findById(recId).orElseThrow().getAllocatedAmount()));
        }
    }

    @Test
    void allocationRacingWithSourceVoucherReversal_serializesAndPreservesConsistency() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL concurrency test");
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

            RaceFixture f = setupRaceFixture(ctx, "VRACE");
            VoucherService voucherService = ctx.getBean(VoucherService.class);
            ArApSettlementService settlementService = ctx.getBean(ArApSettlementService.class);
            AccountingVoucherRepository voucherRepo = ctx.getBean(AccountingVoucherRepository.class);
            ArApAllocationRepository allocRepo = ctx.getBean(ArApAllocationRepository.class);
            JournalEntryRepository jeRepo = ctx.getBean(JournalEntryRepository.class);

            AtomicBoolean allocSuccess = new AtomicBoolean(false);
            AtomicBoolean revSuccess = new AtomicBoolean(false);
            runTwoThreadRace(
                    () -> {
                        ArApAllocationCreateRequest req = new ArApAllocationCreateRequest();
                        req.setPartyType(ArApPartyType.CUSTOMER);
                        req.setPartyId(f.custId);
                        req.setSourceType(ArApAllocationSourceType.VOUCHER);
                        req.setSourceId(f.voucherId);
                        req.setTargetDocumentId(f.invId);
                        req.setAllocatedAmount(new BigDecimal("400.0000"));
                        req.setAllocationDate(LocalDate.now());
                        settlementService.createManualAllocation(f.orgId, req, null, "race@test.com");
                        allocSuccess.set(true);
                    },
                    () -> {
                        voucherService.reverseVoucher(f.orgId, f.voucherId, "Concurrent reversal", null, "race@test.com");
                        revSuccess.set(true);
                    }
            );

            assertNotEquals(allocSuccess.get(), revSuccess.get(),
                    "Exactly one of allocation or source voucher reversal must succeed");

            AccountingVoucher v = voucherRepo.findById(f.voucherId).orElseThrow();
            List<ArApAllocation> active = allocRepo.findByOrganizationIdAndTargetGstDocumentIdAndStatus(
                    f.orgId, f.invId, ArApAllocationStatus.ACTIVE);

            if (allocSuccess.get()) {
                assertEquals("POSTED", v.getStatus());
                assertEquals(1, active.size());
                assertEquals(0L, countReversalJournals(jeRepo, f.voucherJeId));
                assertThrows(IllegalStateException.class, () ->
                        voucherService.reverseVoucher(f.orgId, f.voucherId, "Must fail while active", null, "race@test.com"));

                settlementService.reverseAllocation(
                        f.orgId, active.get(0).getId(), "Unlock voucher", LocalDate.now(), null, "race@test.com");
                voucherService.reverseVoucher(f.orgId, f.voucherId, "Allowed after alloc reversal", null, "race@test.com");
                assertEquals("REVERSED", voucherRepo.findById(f.voucherId).orElseThrow().getStatus());
                assertEquals(1L, countReversalJournals(jeRepo, f.voucherJeId));
            } else {
                assertEquals("REVERSED", v.getStatus());
                assertTrue(active.isEmpty(), "No active allocation may exist on a reversed voucher");
                assertEquals(1L, countReversalJournals(jeRepo, f.voucherJeId));
            }
        }
    }

    @Test
    void allocationRacingWithTargetDocumentReversal_serializesAndPreservesConsistency() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL concurrency test");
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

            RaceFixture f = setupRaceFixture(ctx, "TRACE");
            GstDocumentService gstService = ctx.getBean(GstDocumentService.class);
            ArApSettlementService settlementService = ctx.getBean(ArApSettlementService.class);
            GstDocumentRepository docRepo = ctx.getBean(GstDocumentRepository.class);
            ArApAllocationRepository allocRepo = ctx.getBean(ArApAllocationRepository.class);
            JournalEntryRepository jeRepo = ctx.getBean(JournalEntryRepository.class);

            AtomicBoolean allocSuccess = new AtomicBoolean(false);
            AtomicBoolean revSuccess = new AtomicBoolean(false);
            runTwoThreadRace(
                    () -> {
                        ArApAllocationCreateRequest req = new ArApAllocationCreateRequest();
                        req.setPartyType(ArApPartyType.CUSTOMER);
                        req.setPartyId(f.custId);
                        req.setSourceType(ArApAllocationSourceType.VOUCHER);
                        req.setSourceId(f.voucherId);
                        req.setTargetDocumentId(f.invId);
                        req.setAllocatedAmount(new BigDecimal("400.0000"));
                        req.setAllocationDate(LocalDate.now());
                        settlementService.createManualAllocation(f.orgId, req, null, "race@test.com");
                        allocSuccess.set(true);
                    },
                    () -> {
                        gstService.reverseDocument(f.orgId, f.invId, "Concurrent target reversal", null, "race@test.com");
                        revSuccess.set(true);
                    }
            );

            assertNotEquals(allocSuccess.get(), revSuccess.get(),
                    "Exactly one of allocation or target document reversal must succeed");

            GstDocument inv = docRepo.findByIdAndOrganizationId(f.invId, f.orgId).orElseThrow();
            List<ArApAllocation> active = allocRepo.findByOrganizationIdAndTargetGstDocumentIdAndStatus(
                    f.orgId, f.invId, ArApAllocationStatus.ACTIVE);

            if (allocSuccess.get()) {
                assertEquals(GstDocumentStatus.POSTED, inv.getStatus());
                assertEquals(1, active.size());
                assertEquals(0L, countReversalJournals(jeRepo, f.invJeId));
                assertThrows(IllegalStateException.class, () ->
                        gstService.reverseDocument(f.orgId, f.invId, "Must fail while active", null, "race@test.com"));

                settlementService.reverseAllocation(
                        f.orgId, active.get(0).getId(), "Unlock target", LocalDate.now(), null, "race@test.com");
                gstService.reverseDocument(f.orgId, f.invId, "Allowed after alloc reversal", null, "race@test.com");
                assertEquals(GstDocumentStatus.REVERSED,
                        docRepo.findByIdAndOrganizationId(f.invId, f.orgId).orElseThrow().getStatus());
                assertEquals(1L, countReversalJournals(jeRepo, f.invJeId));
            } else {
                assertEquals(GstDocumentStatus.REVERSED, inv.getStatus());
                assertTrue(active.isEmpty(), "No active allocation may exist on a reversed target document");
                assertEquals(1L, countReversalJournals(jeRepo, f.invJeId));
            }
        }
    }

    @Test
    void allocationRacingWithCreditNoteReversal_serializesAndPreservesConsistency() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL concurrency test");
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

            RaceFixture f = setupRaceFixture(ctx, "CNRACE");
            GstDocumentService gstService = ctx.getBean(GstDocumentService.class);
            ArApSettlementService settlementService = ctx.getBean(ArApSettlementService.class);
            GstDocumentRepository docRepo = ctx.getBean(GstDocumentRepository.class);
            ArApAllocationRepository allocRepo = ctx.getBean(ArApAllocationRepository.class);
            JournalEntryRepository jeRepo = ctx.getBean(JournalEntryRepository.class);

            AtomicBoolean allocSuccess = new AtomicBoolean(false);
            AtomicBoolean revSuccess = new AtomicBoolean(false);
            runTwoThreadRace(
                    () -> {
                        ArApAllocationCreateRequest req = new ArApAllocationCreateRequest();
                        req.setPartyType(ArApPartyType.CUSTOMER);
                        req.setPartyId(f.custId);
                        req.setSourceType(ArApAllocationSourceType.CREDIT_NOTE);
                        req.setSourceId(f.cnId);
                        req.setTargetDocumentId(f.invId);
                        req.setAllocatedAmount(new BigDecimal("300.0000"));
                        req.setAllocationDate(LocalDate.now());
                        settlementService.createManualAllocation(f.orgId, req, null, "race@test.com");
                        allocSuccess.set(true);
                    },
                    () -> {
                        gstService.reverseDocument(f.orgId, f.cnId, "Concurrent CN reversal", null, "race@test.com");
                        revSuccess.set(true);
                    }
            );

            assertNotEquals(allocSuccess.get(), revSuccess.get(),
                    "Exactly one of allocation or Credit Note reversal must succeed");

            GstDocument cn = docRepo.findByIdAndOrganizationId(f.cnId, f.orgId).orElseThrow();
            List<ArApAllocation> active = allocRepo.findByOrganizationIdAndTargetGstDocumentIdAndStatus(
                    f.orgId, f.invId, ArApAllocationStatus.ACTIVE);

            if (allocSuccess.get()) {
                assertEquals(GstDocumentStatus.POSTED, cn.getStatus());
                assertEquals(1, active.size());
                assertEquals(0L, countReversalJournals(jeRepo, f.cnJeId));
                assertThrows(IllegalStateException.class, () ->
                        gstService.reverseDocument(f.orgId, f.cnId, "Must fail while active", null, "race@test.com"));

                settlementService.reverseAllocation(
                        f.orgId, active.get(0).getId(), "Unlock CN", LocalDate.now(), null, "race@test.com");
                gstService.reverseDocument(f.orgId, f.cnId, "Allowed after alloc reversal", null, "race@test.com");
                assertEquals(GstDocumentStatus.REVERSED,
                        docRepo.findByIdAndOrganizationId(f.cnId, f.orgId).orElseThrow().getStatus());
                assertEquals(1L, countReversalJournals(jeRepo, f.cnJeId));
            } else {
                assertEquals(GstDocumentStatus.REVERSED, cn.getStatus());
                assertTrue(active.isEmpty(), "No active allocation may exist on a reversed Credit Note");
                assertEquals(1L, countReversalJournals(jeRepo, f.cnJeId));
            }
        }
    }

    private record RaceFixture(UUID orgId, UUID custId, UUID voucherId, UUID voucherJeId, UUID invId, UUID invJeId, UUID cnId, UUID cnJeId) {}

    private RaceFixture setupRaceFixture(ConfigurableApplicationContext ctx, String tag) {
        OrganizationRepository orgRepo = ctx.getBean(OrganizationRepository.class);
        FinancialYearRepository fyRepo = ctx.getBean(FinancialYearRepository.class);
        AccountingPeriodRepository periodRepo = ctx.getBean(AccountingPeriodRepository.class);
        CustomerRepository custRepo = ctx.getBean(CustomerRepository.class);
        AccountingVoucherRepository voucherRepo = ctx.getBean(AccountingVoucherRepository.class);
        GstDocumentRepository docRepo = ctx.getBean(GstDocumentRepository.class);
        JournalEntryRepository jeRepo = ctx.getBean(JournalEntryRepository.class);

        LocalDate today = LocalDate.now();
        Organization org = new Organization();
        org.setBusinessName("Race Org " + tag);
        org.setBusinessCategory("Retail");
        org.setCountry("India");
        org.setInterfaceLanguage("en");
        org.setCurrency("INR");
        UUID orgId = orgRepo.saveAndFlush(org).getId();

        FinancialYear fy = new FinancialYear();
        fy.setOrganizationId(orgId);
        fy.setName("FY-" + tag);
        fy.setStartDate(today.minusMonths(1));
        fy.setEndDate(today.plusMonths(11));
        UUID fyId = fyRepo.saveAndFlush(fy).getId();

        AccountingPeriod period = new AccountingPeriod();
        period.setOrganizationId(orgId);
        period.setFinancialYearId(fyId);
        period.setPeriodNumber(1);
        period.setPeriodName("Curr-" + tag);
        period.setStartDate(today.withDayOfMonth(1));
        period.setEndDate(today.withDayOfMonth(today.lengthOfMonth()));
        period.setClosed(false);
        periodRepo.saveAndFlush(period);

        Customer cust = Customer.builder().organizationId(orgId).customerCode("C-" + tag).name("Race Cust").build();
        UUID custId = custRepo.saveAndFlush(cust).getId();

        UUID vJeId = createPostedJe(jeRepo, orgId, fyId, period.getId(), "JE-V-" + tag, today);
        UUID iJeId = createPostedJe(jeRepo, orgId, fyId, period.getId(), "JE-I-" + tag, today);
        UUID cJeId = createPostedJe(jeRepo, orgId, fyId, period.getId(), "JE-C-" + tag, today);

        AccountingVoucher receipt = new AccountingVoucher();
        receipt.setOrganizationId(orgId);
        receipt.setVoucherNumber("RV-" + tag);
        receipt.setVoucherType(VoucherType.RECEIPT);
        receipt.setVoucherDate(today);
        receipt.setCustomerId(custId);
        receipt.setAmount(new BigDecimal("1000.0000"));
        receipt.setStatus("POSTED");
        receipt.setJournalEntryId(vJeId);
        UUID voucherId = voucherRepo.saveAndFlush(receipt).getId();

        GstDocument inv = new GstDocument();
        inv.setId(UUID.randomUUID());
        inv.setOrganizationId(orgId);
        inv.setDocumentType(GstDocumentType.SALES_INVOICE);
        inv.setDocumentNumber("INV-" + tag);
        inv.setDocumentDate(today);
        inv.setPartyType(GstPartyType.CUSTOMER);
        inv.setPartyId(custId);
        inv.setPartyName("Race Cust");
        inv.setSupplierStateCode("27");
        inv.setPlaceOfSupplyStateCode("27");
        inv.setSupplyType(GstSupplyType.INTRA_STATE);
        inv.setStatus(GstDocumentStatus.POSTED);
        inv.setTaxableTotal(new BigDecimal("1000.0000"));
        inv.setGrandTotal(new BigDecimal("1000.0000"));
        inv.setOutstandingAmount(new BigDecimal("1000.0000"));
        inv.setJournalEntryId(iJeId);
        UUID invId = docRepo.saveAndFlush(inv).getId();

        GstDocument cn = new GstDocument();
        cn.setId(UUID.randomUUID());
        cn.setOrganizationId(orgId);
        cn.setDocumentType(GstDocumentType.SALES_CREDIT_NOTE);
        cn.setDocumentNumber("SCN-" + tag);
        cn.setDocumentDate(today);
        cn.setPartyType(GstPartyType.CUSTOMER);
        cn.setPartyId(custId);
        cn.setPartyName("Race Cust");
        cn.setSupplierStateCode("27");
        cn.setPlaceOfSupplyStateCode("27");
        cn.setSupplyType(GstSupplyType.INTRA_STATE);
        cn.setStatus(GstDocumentStatus.POSTED);
        cn.setTaxableTotal(new BigDecimal("500.0000"));
        cn.setGrandTotal(new BigDecimal("500.0000"));
        cn.setOutstandingAmount(BigDecimal.ZERO.setScale(4));
        cn.setJournalEntryId(cJeId);
        UUID cnId = docRepo.saveAndFlush(cn).getId();

        return new RaceFixture(orgId, custId, voucherId, vJeId, invId, iJeId, cnId, cJeId);
    }

    private UUID createPostedJe(JournalEntryRepository jeRepo, UUID orgId, UUID fyId, UUID periodId, String number, LocalDate date) {
        JournalEntry je = new JournalEntry();
        je.setOrganizationId(orgId);
        je.setEntryNumber(number);
        je.setEntryDate(date);
        je.setFinancialYearId(fyId);
        je.setFinancialPeriodId(periodId);
        je.setStatus(JournalEntryStatus.POSTED);
        je.setTotalDebit(new BigDecimal("1000.0000"));
        je.setTotalCredit(new BigDecimal("1000.0000"));
        return jeRepo.saveAndFlush(je).getId();
    }

    private long countReversalJournals(JournalEntryRepository jeRepo, UUID originalJeId) {
        return jeRepo.findAll().stream()
                .filter(je -> originalJeId.equals(je.getReversalOfEntryId()))
                .count();
    }

    @FunctionalInterface
    private interface ThrowingTask {
        void run() throws Exception;
    }

    private void runTwoThreadRace(ThrowingTask t1, ThrowingTask t2) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Future<?> f1 = pool.submit(() -> {
            ready.countDown();
            start.await();
            try { t1.run(); } catch (Exception ignored) {}
            return null;
        });
        Future<?> f2 = pool.submit(() -> {
            ready.countDown();
            start.await();
            try { t2.run(); } catch (Exception ignored) {}
            return null;
        });
        ready.await();
        start.countDown();
        f1.get(15, TimeUnit.SECONDS);
        f2.get(15, TimeUnit.SECONDS);
        pool.shutdown();
    }
}
