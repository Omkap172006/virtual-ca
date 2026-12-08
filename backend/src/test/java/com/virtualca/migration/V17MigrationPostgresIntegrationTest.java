package com.virtualca.migration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class V17MigrationPostgresIntegrationTest {

    @Test
    void v17BackfillAndConstraints_verifiedOnPrePopulatedV16Database() throws SQLException {
        String envUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        if (envUrl != null && !envUrl.isBlank()) {
            String user = System.getenv("TEST_POSTGRES_USER") != null ? System.getenv("TEST_POSTGRES_USER") : "postgres";
            String pass = System.getenv("TEST_POSTGRES_PASSWORD") != null ? System.getenv("TEST_POSTGRES_PASSWORD") : "postgres";
            runMigrationAndConstraintSuite(envUrl, user, pass);
            return;
        }
        Assumptions.assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker not available");
        try (PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine")
                .withDatabaseName("virtualca_v17_test")
                .withUsername("postgres")
                .withPassword("postgres")) {
            postgres.start();
            runMigrationAndConstraintSuite(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        }
    }

    private void runMigrationAndConstraintSuite(String jdbcUrl, String user, String pass) throws SQLException {
        String tempDb = "v17_it_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        int qIdx = jdbcUrl.indexOf('?');
        String baseWithoutQuery = qIdx >= 0 ? jdbcUrl.substring(0, qIdx) : jdbcUrl;
        String query = qIdx >= 0 ? jdbcUrl.substring(qIdx) : "";
        int lastSlash = baseWithoutQuery.lastIndexOf('/');
        String dbJdbcUrl = baseWithoutQuery.substring(0, lastSlash + 1) + tempDb + query;

        try (Connection admin = DriverManager.getConnection(jdbcUrl, user, pass);
             Statement st = admin.createStatement()) {
            st.execute("CREATE DATABASE " + tempDb);
        }

        try {
            // 1. Migrate V1..V16 in an isolated fresh database
            Flyway.configure()
                    .dataSource(dbJdbcUrl, user, pass)
                    .locations("classpath:db/migration")
                    .target("16")
                    .load()
                    .migrate();

        UUID orgA = UUID.randomUUID();
        UUID orgB = UUID.randomUUID();
        UUID custA = UUID.randomUUID();
        UUID custB = UUID.randomUUID();
        UUID suppA = UUID.randomUUID();
        UUID suppB = UUID.randomUUID();

        UUID postedSi = UUID.randomUUID();
        UUID postedPb = UUID.randomUUID();
        UUID postedRcmPb = UUID.randomUUID();
        UUID postedSdn = UUID.randomUUID();
        UUID postedRcmPdn = UUID.randomUUID();
        UUID postedScn = UUID.randomUUID();
        UUID postedPcn = UUID.randomUUID();
        UUID reversalDoc = UUID.randomUUID();
        UUID draftInv = UUID.randomUUID();
        UUID approvedInv = UUID.randomUUID();
        UUID cancelledInv = UUID.randomUUID();
        UUID reversedInv = UUID.randomUUID();
        UUID orgBInv = UUID.randomUUID();

        UUID receiptA = UUID.randomUUID();
        UUID paymentA = UUID.randomUUID();
        UUID receiptB = UUID.randomUUID();

        // 2. Seed representative V16 records before applying V17
        try (Connection conn = DriverManager.getConnection(dbJdbcUrl, user, pass)) {
            conn.setAutoCommit(false);

            insertOrg(conn, orgA, "Org A");
            insertOrg(conn, orgB, "Org B");
            insertCustomer(conn, custA, orgA, "CUST-A1", "Customer A");
            insertCustomer(conn, custB, orgB, "CUST-B1", "Customer B");
            insertSupplier(conn, suppA, orgA, "SUPP-A1", "Supplier A");
            insertSupplier(conn, suppB, orgB, "SUPP-B1", "Supplier B");

            insertGstDoc(conn, postedSi, orgA, "SALES_INVOICE", "INV-1", "CUSTOMER", custA, "POSTED", false, null, "1000.0000", "1180.0000");
            insertGstDoc(conn, postedPb, orgA, "PURCHASE_BILL", "PB-1", "SUPPLIER", suppA, "POSTED", false, null, "1000.0000", "1180.0000");
            insertGstDoc(conn, postedRcmPb, orgA, "PURCHASE_BILL", "PB-RCM-1", "SUPPLIER", suppA, "POSTED", true, null, "1000.0000", "1180.0000");
            insertGstDoc(conn, postedSdn, orgA, "SALES_DEBIT_NOTE", "SDN-1", "CUSTOMER", custA, "POSTED", false, null, "500.0000", "590.0000");
            insertGstDoc(conn, postedRcmPdn, orgA, "PURCHASE_DEBIT_NOTE", "PDN-RCM-1", "SUPPLIER", suppA, "POSTED", true, null, "500.0000", "590.0000");
            insertGstDoc(conn, postedScn, orgA, "SALES_CREDIT_NOTE", "SCN-1", "CUSTOMER", custA, "POSTED", false, null, "200.0000", "236.0000");
            insertGstDoc(conn, postedPcn, orgA, "PURCHASE_CREDIT_NOTE", "PCN-1", "SUPPLIER", suppA, "POSTED", false, null, "200.0000", "236.0000");
            insertGstDoc(conn, reversedInv, orgA, "SALES_INVOICE", "INV-REV-ORIG", "CUSTOMER", custA, "REVERSED", false, null, "1000.0000", "1180.0000");
            insertGstDoc(conn, reversalDoc, orgA, "SALES_INVOICE", "REV-INV-1", "CUSTOMER", custA, "POSTED", false, reversedInv, "1000.0000", "1180.0000");
            insertGstDoc(conn, draftInv, orgA, "SALES_INVOICE", "INV-DRAFT", "CUSTOMER", custA, "DRAFT", false, null, "1000.0000", "1180.0000");
            insertGstDoc(conn, approvedInv, orgA, "SALES_INVOICE", "INV-APPR", "CUSTOMER", custA, "APPROVED", false, null, "1000.0000", "1180.0000");
            insertGstDoc(conn, cancelledInv, orgA, "SALES_INVOICE", "INV-CANC", "CUSTOMER", custA, "CANCELLED", false, null, "1000.0000", "1180.0000");
            insertGstDoc(conn, orgBInv, orgB, "SALES_INVOICE", "INV-B1", "CUSTOMER", custB, "POSTED", false, null, "500.0000", "590.0000");

            insertVoucher(conn, receiptA, orgA, "RV-1", "RECEIPT", custA, null, "1000.0000", "POSTED");
            insertVoucher(conn, paymentA, orgA, "PV-1", "PAYMENT", null, suppA, "1000.0000", "POSTED");
            insertVoucher(conn, receiptB, orgB, "RV-B1", "RECEIPT", custB, null, "500.0000", "POSTED");

            conn.commit();
        }

        // 3. Apply V17
        Flyway.configure()
                .dataSource(dbJdbcUrl, user, pass)
                .locations("classpath:db/migration")
                .target("17")
                .load()
                .migrate();

        // 4. Verify backfill values & constraint rejections
        try (Connection conn = DriverManager.getConnection(dbJdbcUrl, user, pass)) {
            assertDocSettlement(conn, postedSi, "0.0000", "1180.0000", "UNPAID");
            assertDocSettlement(conn, postedPb, "0.0000", "1180.0000", "UNPAID");
            assertDocSettlement(conn, postedRcmPb, "0.0000", "1000.0000", "UNPAID");
            assertDocSettlement(conn, postedSdn, "0.0000", "590.0000", "UNPAID");
            assertDocSettlement(conn, postedRcmPdn, "0.0000", "500.0000", "UNPAID");

            assertDocSettlement(conn, postedScn, "0.0000", "0.0000", "UNPAID");
            assertDocSettlement(conn, postedPcn, "0.0000", "0.0000", "UNPAID");
            assertDocSettlement(conn, reversalDoc, "0.0000", "0.0000", "UNPAID");
            assertDocSettlement(conn, draftInv, "0.0000", "0.0000", "UNPAID");
            assertDocSettlement(conn, approvedInv, "0.0000", "0.0000", "UNPAID");
            assertDocSettlement(conn, cancelledInv, "0.0000", "0.0000", "UNPAID");
            assertDocSettlement(conn, reversedInv, "0.0000", "0.0000", "UNPAID");

            assertVoucherAllocated(conn, receiptA, "0.0000");
            assertVoucherAllocated(conn, paymentA, "0.0000");

            // 5. Database constraint tests inside rolled-back transaction
            conn.setAutoCommit(false);

            // Valid insert succeeds (will be rolled back at end)
            insertAllocation(conn, orgA, "CUSTOMER", custA, null, "VOUCHER", receiptA, null, postedSi, "100.0000", "ACTIVE");

            // 12 required invalid inserts must all be rejected by DB constraints
            assertSqlRejected(conn, () -> insertAllocation(conn, orgA, "CUSTOMER", null, null, "VOUCHER", receiptA, null, postedSi, "100.0000", "ACTIVE"));
            assertSqlRejected(conn, () -> insertAllocation(conn, orgA, "CUSTOMER", custA, suppA, "VOUCHER", receiptA, null, postedSi, "100.0000", "ACTIVE"));
            assertSqlRejected(conn, () -> insertAllocation(conn, orgA, "SUPPLIER", null, null, "VOUCHER", paymentA, null, postedPb, "100.0000", "ACTIVE"));
            assertSqlRejected(conn, () -> insertAllocation(conn, orgA, "SUPPLIER", custA, suppA, "VOUCHER", paymentA, null, postedPb, "100.0000", "ACTIVE"));
            assertSqlRejected(conn, () -> insertAllocation(conn, orgA, "CUSTOMER", custB, null, "VOUCHER", receiptA, null, postedSi, "100.0000", "ACTIVE"));
            assertSqlRejected(conn, () -> insertAllocation(conn, orgA, "SUPPLIER", null, suppB, "VOUCHER", paymentA, null, postedPb, "100.0000", "ACTIVE"));
            assertSqlRejected(conn, () -> insertAllocation(conn, orgA, "CUSTOMER", custA, null, "VOUCHER", receiptB, null, postedSi, "100.0000", "ACTIVE"));
            assertSqlRejected(conn, () -> insertAllocation(conn, orgA, "CUSTOMER", custA, null, "CREDIT_NOTE", null, orgBInv, postedSi, "100.0000", "ACTIVE"));
            assertSqlRejected(conn, () -> insertAllocation(conn, orgA, "CUSTOMER", custA, null, "VOUCHER", receiptA, null, orgBInv, "100.0000", "ACTIVE"));
            assertSqlRejected(conn, () -> insertAllocation(conn, orgA, "CUSTOMER", custA, null, "VOUCHER", receiptA, null, postedSi, "0.0000", "ACTIVE"));
            assertSqlRejected(conn, () -> insertAllocation(conn, orgA, "CUSTOMER", custA, null, "VOUCHER", receiptA, null, postedSi, "-10.0000", "ACTIVE"));
            assertSqlRejected(conn, () -> insertAllocation(conn, orgA, "CUSTOMER", custA, null, "VOUCHER", receiptA, null, postedSi, "100.0000", "INVALID"));
            assertSqlRejected(conn, () -> insertAllocation(conn, orgA, "CUSTOMER", custA, null, "VOUCHER", receiptA, postedScn, postedSi, "100.0000", "ACTIVE"));

            conn.rollback();
        }
        } finally {
            try (Connection admin = DriverManager.getConnection(jdbcUrl, user, pass);
                 Statement st = admin.createStatement()) {
                st.execute("SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = '" + tempDb + "' AND pid <> pg_backend_pid()");
                st.execute("DROP DATABASE IF EXISTS " + tempDb);
            } catch (SQLException ignored) {
                // Best-effort cleanup for disposable test database
            }
        }
    }

    @FunctionalInterface
    private interface SqlAction {
        void run() throws SQLException;
    }

    private static void assertSqlRejected(Connection conn, SqlAction action) throws SQLException {
        Savepoint sp = conn.setSavepoint();
        try {
            assertThrows(SQLException.class, action::run);
        } finally {
            conn.rollback(sp);
        }
    }

    private static void insertOrg(Connection conn, UUID id, String name) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO organization (id, business_name, business_category, country, interface_language, currency) VALUES (?, ?, 'Retail', 'India', 'en', 'INR')")) {
            ps.setObject(1, id);
            ps.setString(2, name);
            ps.executeUpdate();
        }
    }

    private static void insertCustomer(Connection conn, UUID id, UUID orgId, String code, String name) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO customer (id, organization_id, customer_code, name) VALUES (?, ?, ?, ?)")) {
            ps.setObject(1, id);
            ps.setObject(2, orgId);
            ps.setString(3, code);
            ps.setString(4, name);
            ps.executeUpdate();
        }
    }

    private static void insertSupplier(Connection conn, UUID id, UUID orgId, String code, String name) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO supplier (id, organization_id, supplier_code, name) VALUES (?, ?, ?, ?)")) {
            ps.setObject(1, id);
            ps.setObject(2, orgId);
            ps.setString(3, code);
            ps.setString(4, name);
            ps.executeUpdate();
        }
    }

    private static void insertGstDoc(Connection conn, UUID id, UUID orgId, String docType, String docNum,
                                     String partyType, UUID partyId, String status, boolean rcm,
                                     UUID reversalOfId, String taxable, String grand) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO gst_document (id, organization_id, document_type, document_number, document_date, " +
                "party_type, party_id, party_name, supplier_state_code, place_of_supply_state_code, supply_type, " +
                "reverse_charge, status, reversal_of_document_id, taxable_total, grand_total) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, 'Party', '27', '27', 'INTRA_STATE', ?, ?, ?, ?, ?)")) {
            ps.setObject(1, id);
            ps.setObject(2, orgId);
            ps.setString(3, docType);
            ps.setString(4, docNum);
            ps.setObject(5, LocalDate.of(2026, 4, 10));
            ps.setString(6, partyType);
            ps.setObject(7, partyId);
            ps.setBoolean(8, rcm);
            ps.setString(9, status);
            ps.setObject(10, reversalOfId);
            ps.setBigDecimal(11, new BigDecimal(taxable));
            ps.setBigDecimal(12, new BigDecimal(grand));
            ps.executeUpdate();
        }
    }

    private static void insertVoucher(Connection conn, UUID id, UUID orgId, String num, String type,
                                      UUID custId, UUID suppId, String amount, String status) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO accounting_voucher (id, organization_id, voucher_number, voucher_type, voucher_date, " +
                "amount, customer_id, supplier_id, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setObject(1, id);
            ps.setObject(2, orgId);
            ps.setString(3, num);
            ps.setString(4, type);
            ps.setObject(5, LocalDate.of(2026, 4, 10));
            ps.setBigDecimal(6, new BigDecimal(amount));
            ps.setObject(7, custId);
            ps.setObject(8, suppId);
            ps.setString(9, status);
            ps.executeUpdate();
        }
    }

    private static void insertAllocation(Connection conn, UUID orgId, String partyType, UUID custId, UUID suppId,
                                         String srcType, UUID srcVoucherId, UUID srcDocId, UUID targetDocId,
                                         String amount, String status) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO ar_ap_allocation (id, organization_id, party_type, customer_id, supplier_id, " +
                "source_type, source_voucher_id, source_gst_document_id, target_gst_document_id, " +
                "allocated_amount, allocation_date, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setObject(1, UUID.randomUUID());
            ps.setObject(2, orgId);
            ps.setString(3, partyType);
            ps.setObject(4, custId);
            ps.setObject(5, suppId);
            ps.setString(6, srcType);
            ps.setObject(7, srcVoucherId);
            ps.setObject(8, srcDocId);
            ps.setObject(9, targetDocId);
            ps.setBigDecimal(10, new BigDecimal(amount));
            ps.setObject(11, LocalDate.of(2026, 4, 15));
            ps.setString(12, status);
            ps.executeUpdate();
        }
    }

    private static void assertDocSettlement(Connection conn, UUID docId, String expectedPaid,
                                            String expectedOutstanding, String expectedStatus) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT paid_amount, outstanding_amount, settlement_status FROM gst_document WHERE id = ?")) {
            ps.setObject(1, docId);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(0, new BigDecimal(expectedPaid).compareTo(rs.getBigDecimal(1)));
                assertEquals(0, new BigDecimal(expectedOutstanding).compareTo(rs.getBigDecimal(2)));
                assertEquals(expectedStatus, rs.getString(3));
            }
        }
    }

    private static void assertVoucherAllocated(Connection conn, UUID voucherId, String expectedAllocated) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT allocated_amount FROM accounting_voucher WHERE id = ?")) {
            ps.setObject(1, voucherId);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(0, new BigDecimal(expectedAllocated).compareTo(rs.getBigDecimal(1)));
            }
        }
    }
}
