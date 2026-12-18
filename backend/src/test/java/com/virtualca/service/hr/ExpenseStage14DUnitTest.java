package com.virtualca.service.hr;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.hr.*;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.FinancialYear;
import com.virtualca.model.hr.ExpenseAccountingStatus;
import com.virtualca.model.hr.ExpenseClaimStatus;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.FinancialYearRepository;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseStage14DUnitTest {

    @Mock private FinancialYearRepository financialYearRepository;
    @Mock private EntityManager entityManager;
    @Mock private ExpenseReportService mockReportService;
    @Mock private ExpenseReimbursementService mockReimbursementService;
    @Mock private OrganizationRepository organizationRepository;

    private ExpenseReportService reportService;
    private ExpenseExportService exportService;

    private final UUID orgId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        reportService = new ExpenseReportService(financialYearRepository);
        reportService.setEntityManager(entityManager);
        exportService = new ExpenseExportService(mockReportService, mockReimbursementService, organizationRepository);
    }

    @Test
    void resolveDateWindow_respectsFinancialYearAndRejectsInvertedDates() {
        UUID fyId = UUID.randomUUID();
        FinancialYear fy = new FinancialYear();
        fy.setId(fyId);
        fy.setOrganizationId(orgId);
        fy.setStartDate(LocalDate.of(2026, 4, 1));
        fy.setEndDate(LocalDate.of(2027, 3, 31));
        when(financialYearRepository.findById(fyId)).thenReturn(Optional.of(fy));

        ExpenseReportService.DateWindow win = reportService.resolveDateWindow(
                orgId, fyId, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 6, 1));
        assertEquals(LocalDate.of(2026, 4, 1), win.fromDate());
        assertEquals(LocalDate.of(2027, 3, 31), win.toDate());

        assertThrows(IllegalArgumentException.class, () ->
                reportService.resolveDateWindow(orgId, null, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 5, 1)));
    }

    @Test
    void exportService_sanitizesFormulasAndRendersCsvXlsxPdf() {
        assertEquals("'=SUM(A1:A2)", exportService.sanitizeFormula("=SUM(A1:A2)"));
        assertEquals("'+123", exportService.sanitizeFormula("+123"));
        assertEquals("'-123", exportService.sanitizeFormula("-123"));
        assertEquals("'@cmd", exportService.sanitizeFormula("@cmd"));
        assertEquals("'\tcmd", exportService.sanitizeFormula("\tcmd"));
        assertEquals("'\rcmd", exportService.sanitizeFormula("\rcmd"));

        Organization org = Organization.builder().id(orgId).businessName("Acme India Pvt Ltd").build();
        when(organizationRepository.findById(orgId)).thenReturn(Optional.of(org));

        ExpenseClaimRegisterRow r1 = new ExpenseClaimRegisterRow();
        r1.setClaimNumber("EXP-001");
        r1.setEmployeeCode("EMP-1");
        r1.setEmployeeName("=EVIL()");
        r1.setDepartmentName("Sales");
        r1.setClaimDate(LocalDate.of(2026, 5, 10));
        r1.setTotalAmount(new BigDecimal("1250.50"));
        r1.setStatus(ExpenseClaimStatus.ACCRUED);
        r1.setAccountingStatus(ExpenseAccountingStatus.POSTED);
        r1.setJournalEntryNumber("JE-001");
        r1.setPaidAmount(new BigDecimal("250.00"));
        r1.setOutstandingAmount(new BigDecimal("1000.50"));

        when(mockReportService.getClaimRegister(orgId, null, null, null, null, null, null, null, null, null, null, null, null, 0, 100))
                .thenReturn(new PaginatedResponse<>(List.of(r1), 0, 100, 1, 1, true));

        byte[] csv = exportService.exportClaimRegister(orgId, null, null, null, null, null, null, null, null, null, null, null, null, ExportFormat.CSV);
        String csvText = new String(csv, StandardCharsets.UTF_8);
        assertTrue(csvText.contains("\"'=EVIL()\""));
        assertTrue(csvText.contains("\"1000.50\""));

        byte[] xlsx = exportService.exportClaimRegister(orgId, null, null, null, null, null, null, null, null, null, null, null, null, ExportFormat.XLSX);
        assertTrue(xlsx.length > 100);

        byte[] pdf = exportService.exportClaimRegister(orgId, null, null, null, null, null, null, null, null, null, null, null, null, ExportFormat.PDF);
        assertTrue(new String(pdf, 0, 4, StandardCharsets.US_ASCII).equals("%PDF"));
    }

    @Test
    void agingReport_assignsBucketsCorrectly() {
        Query q = mock(Query.class);
        when(entityManager.createNativeQuery(anyString())).thenReturn(q);
        LocalDate asOf = LocalDate.of(2026, 8, 1);

        UUID c1 = UUID.randomUUID();
        UUID c2 = UUID.randomUUID();
        UUID e1 = UUID.randomUUID();
        Object[] row1 = new Object[]{
                c1, "EXP-1", e1, "E1", "User 1", "Ops", Date.valueOf(LocalDate.of(2026, 7, 20)), null,
                new BigDecimal("500.00"), "ACCRUED", null, null, null, "POSTED", "JE-1",
                new BigDecimal("500.00"), BigDecimal.ZERO, Date.valueOf(LocalDate.of(2026, 7, 20))
        };
        Object[] row2 = new Object[]{
                c2, "EXP-2", e1, "E1", "User 1", "Ops", Date.valueOf(LocalDate.of(2026, 4, 1)), null,
                new BigDecimal("300.00"), "PARTIALLY_PAID", null, null, null, "POSTED", "JE-2",
                new BigDecimal("300.00"), new BigDecimal("100.00"), Date.valueOf(LocalDate.of(2026, 4, 1))
        };
        when(q.getResultList()).thenReturn(List.of(row1, row2));

        ExpenseAgingReportResponse aging = reportService.getAgingReport(orgId, asOf, null, null, null);
        assertEquals(0, new BigDecimal("700.0000").compareTo(aging.getTotalOutstandingPayable()));
        assertEquals(4, aging.getBuckets().size());
        assertEquals(1, aging.getBuckets().get(0).getClaimCount()); // 0-30 days
        assertEquals(1, aging.getBuckets().get(3).getClaimCount()); // 90+ days
    }

    @Test
    void reconciliation_detectsMissingAccountingRecordAndVoucherMismatch() {
        Query summaryQ = mock(Query.class);
        Query allocQ = mock(Query.class);
        Query mismatchQ = mock(Query.class);
        Query voucherQ = mock(Query.class);
        when(entityManager.createNativeQuery(anyString())).thenReturn(summaryQ, allocQ, mismatchQ, voucherQ);

        when(summaryQ.getSingleResult()).thenReturn(new Object[]{0L, BigDecimal.ZERO, 1L, new BigDecimal("1000"), 0L, BigDecimal.ZERO});
        when(allocQ.getSingleResult()).thenReturn(new Object[]{1L, new BigDecimal("400"), 0L, BigDecimal.ZERO});

        UUID claimId = UUID.randomUUID();
        Object[] missingRow = new Object[]{
                claimId, "EXP-MISSING", "ACCRUED", null, new BigDecimal("500"), BigDecimal.ZERO, BigDecimal.ZERO, null
        };
        when(mismatchQ.getResultList()).thenReturn(List.<Object[]>of(missingRow));

        Object[] voucherRow = new Object[]{
                claimId, "EXP-VOUCHER", "PARTIALLY_PAID", "POSTED", new BigDecimal("1000"), new BigDecimal("1000"),
                new BigDecimal("400"), "REVERSED", new BigDecimal("400")
        };
        when(voucherQ.getResultList()).thenReturn(List.<Object[]>of(voucherRow));

        ExpenseAccountingReconciliationResponse rec = reportService.getAccountingReconciliation(orgId, null, null, null);
        assertEquals(2, rec.getMismatches().size());
        assertEquals("MISSING_ACCOUNTING_RECORD", rec.getMismatches().get(0).getIssueType());
        assertEquals("ALLOCATION_VOUCHER_MISMATCH", rec.getMismatches().get(1).getIssueType());
    }
}
