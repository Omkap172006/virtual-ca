package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.arap.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.ArApPartyType;
import com.virtualca.model.accounting.Supplier;
import com.virtualca.model.gst.GstDocumentType;
import com.virtualca.model.gst.GstSettlementStatus;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.ArApAllocationRepository;
import com.virtualca.repository.accounting.ArApReportRepository;
import com.virtualca.repository.accounting.CustomerRepository;
import com.virtualca.repository.accounting.SupplierRepository;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArApReportServiceTest {

    @Mock private ArApReportRepository reportRepository;
    @Mock private ArApAllocationRepository allocationRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private SupplierRepository supplierRepository;
    @Mock private OrganizationRepository organizationRepository;
    @Mock private ArApSettlementService settlementService;

    private ArApReportService reportService;
    private ArApExportService exportService;
    private UUID orgId;

    @BeforeEach
    void setUp() {
        reportService = new ArApReportService(
                reportRepository, allocationRepository, customerRepository, supplierRepository,
                organizationRepository, settlementService);
        exportService = new ArApExportService(reportService);
        orgId = UUID.randomUUID();
    }

    @Test
    void msmeReport_distinguishesMetadataAndNeverClaimsStatutoryCompliance() {
        Organization org = new Organization();
        org.setId(orgId);
        org.setCurrency("INR");
        when(organizationRepository.findById(orgId)).thenReturn(Optional.of(org));

        UUID s1 = UUID.randomUUID();
        UUID s2 = UUID.randomUUID();
        UUID s3 = UUID.randomUUID();
        LocalDate asOf = LocalDate.of(2026, 5, 15);

        ArApReportRepository.MsmeAggregates agg = new ArApReportRepository.MsmeAggregates(
                2L,
                new BigDecimal("15000.0000"),
                new BigDecimal("10000.0000"),
                1L,
                3L,
                List.of(
                        new ArApReportRepository.ArApMsmeRawRow(
                                s1, "SUP-1", "Alpha Micro", true, "UDYAM-MH-01-0001111",
                                new BigDecimal("10000.0000"), new BigDecimal("10000.0000"),
                                LocalDate.of(2026, 4, 1), 44, 1L),
                        new ArApReportRepository.ArApMsmeRawRow(
                                s2, "SUP-2", "Beta MSME Missing Udyam", true, null,
                                new BigDecimal("5000.0000"), BigDecimal.ZERO.setScale(4),
                                LocalDate.of(2026, 5, 25), 0, 1L),
                        new ArApReportRepository.ArApMsmeRawRow(
                                s3, "SUP-3", "Gamma Corp", false, null,
                                new BigDecimal("8000.0000"), new BigDecimal("8000.0000"),
                                LocalDate.of(2026, 4, 1), 44, 1L)
                )
        );

        when(reportRepository.fetchMsmeSuppliers(eq(orgId), eq(asOf), eq("ALL"), eq(false), eq(15), isNull(), eq(0), eq(20)))
                .thenReturn(agg);

        ArApMsmeReportDto report = reportService.getMsmeSupplierReport(orgId, asOf, "ALL", false, 15, null, 0, 20);

        assertTrue(report.statutoryDisclaimer().contains("Section 43B(h)"));
        assertTrue(report.statutoryDisclaimer().contains("Informational only"));
        assertEquals(3, report.suppliers().getContent().size());

        ArApMsmeSupplierRowDto r1 = report.suppliers().getContent().get(0);
        assertEquals("MSME_UDYAM_RECORDED", r1.msmeMetadataStatus());
        assertEquals(ArApReportService.STATUTORY_UNAVAILABLE_STATUS, r1.statutoryComplianceStatus());
        assertTrue(r1.informationalAlert());

        ArApMsmeSupplierRowDto r2 = report.suppliers().getContent().get(1);
        assertEquals("MSME_UDYAM_MISSING", r2.msmeMetadataStatus());
        assertEquals(ArApReportService.STATUTORY_UNAVAILABLE_STATUS, r2.statutoryComplianceStatus());
        assertFalse(r2.informationalAlert());

        ArApMsmeSupplierRowDto r3 = report.suppliers().getContent().get(2);
        assertEquals("NON_MSME", r3.msmeMetadataStatus());
        assertEquals(ArApReportService.STATUTORY_UNAVAILABLE_STATUS, r3.statutoryComplianceStatus());
        assertFalse(r3.informationalAlert());
    }

    @Test
    void partyAgingDetail_rejectsCrossOrgParty() {
        UUID foreignParty = UUID.randomUUID();
        when(supplierRepository.findByIdAndOrganizationId(foreignParty, orgId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                reportService.getPartyAgingDetail(orgId, ArApPartyType.SUPPLIER, foreignParty, LocalDate.now(), 0, 20));
    }

    @Test
    void exports_matchTotalsAndEscapeFormulaInjectionInCsvAndXlsx() throws Exception {
        Organization org = new Organization();
        org.setId(orgId);
        org.setCurrency("INR");
        when(organizationRepository.findById(orgId)).thenReturn(Optional.of(org));

        LocalDate asOf = LocalDate.of(2026, 5, 15);
        ArApAgingSummaryDto summary = new ArApAgingSummaryDto(
                orgId, ArApPartyType.CUSTOMER, asOf, "INR",
                new BigDecimal("1250.0000"), new BigDecimal("750.0000"),
                new BigDecimal("500.0000"), new BigDecimal("750.0000"),
                BigDecimal.ZERO.setScale(4), BigDecimal.ZERO.setScale(4), BigDecimal.ZERO.setScale(4),
                2L, 1L, 1L);
        when(reportRepository.fetchAgingSummary(orgId, ArApPartyType.CUSTOMER, asOf, "INR")).thenReturn(summary);

        ArApPartyAgingRowDto row = new ArApPartyAgingRowDto(
                UUID.randomUUID(), ArApPartyType.CUSTOMER, "=CMD()", "+Evil Customer",
                false, null,
                new BigDecimal("1250.0000"), new BigDecimal("750.0000"),
                new BigDecimal("500.0000"), new BigDecimal("750.0000"),
                BigDecimal.ZERO.setScale(4), BigDecimal.ZERO.setScale(4), BigDecimal.ZERO.setScale(4),
                2L, 1L, 15);
        when(reportRepository.fetchPartyAging(eq(orgId), eq(ArApPartyType.CUSTOMER), eq(asOf), isNull(), eq(false), eq(false), isNull(), eq(0), eq(100)))
                .thenReturn(new PaginatedResponse<>(List.of(row), 0, 100, 1L, 1, true));

        byte[] csvBytes = exportService.exportReport(
                orgId, "receivables-aging", ExportFormat.CSV, ArApPartyType.CUSTOMER, null, asOf, null, false, false, "ALL", null, 0);
        String csv = new String(csvBytes, StandardCharsets.UTF_8);
        assertTrue(csv.contains("'=CMD()"), "CSV must neutralize leading '=' formula");
        assertTrue(csv.contains("'+Evil Customer"), "CSV must neutralize leading '+' formula");
        assertTrue(csv.contains("1250.0000"));
        assertTrue(csv.contains("Currency: INR"));

        byte[] xlsxBytes = exportService.exportReport(
                orgId, "receivables-aging", ExportFormat.XLSX, ArApPartyType.CUSTOMER, null, asOf, null, false, false, "ALL", null, 0);
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            assertEquals("'=CMD()", wb.getSheetAt(0).getRow(3).getCell(0).getStringCellValue());
            assertEquals("'+Evil Customer", wb.getSheetAt(0).getRow(3).getCell(1).getStringCellValue());
            assertEquals("1250.0000", wb.getSheetAt(0).getRow(4).getCell(4).getStringCellValue());
        }

        byte[] pdfBytes = exportService.exportReport(
                orgId, "receivables-aging", ExportFormat.PDF, ArApPartyType.CUSTOMER, null, asOf, null, false, false, "ALL", null, 0);
        assertTrue(pdfBytes.length > 100);
        assertEquals("%PDF", new String(pdfBytes, 0, 4, StandardCharsets.US_ASCII));
    }
}
