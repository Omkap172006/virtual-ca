package com.virtualca.service.accounting;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.arap.*;
import com.virtualca.model.accounting.ArApPartyType;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ArApExportService {

    public static final int MAX_EXPORT_ROWS = 10_000;
    private static final int BATCH_PAGE_SIZE = 100;

    private final ArApReportService reportService;

    public ArApExportService(ArApReportService reportService) {
        this.reportService = reportService;
    }

    @Transactional(readOnly = true)
    public byte[] exportReport(UUID organizationId,
                               String reportType,
                               ExportFormat format,
                               ArApPartyType partyType,
                               UUID partyId,
                               LocalDate asOfDate,
                               String search,
                               boolean overdueOnly,
                               boolean msmeOnly,
                               String msmeFilter,
                               ArApAgingBucket agingBucket,
                               int alertThresholdDays) {
        return exportReport(organizationId, reportType, format, partyType, partyId, asOfDate,
                search, overdueOnly, msmeOnly, msmeFilter, agingBucket, alertThresholdDays, null, null);
    }

    @Transactional(readOnly = true)
    public byte[] exportReport(UUID organizationId,
                               String reportType,
                               ExportFormat format,
                               ArApPartyType partyType,
                               UUID partyId,
                               LocalDate asOfDate,
                               String search,
                               boolean overdueOnly,
                               boolean msmeOnly,
                               String msmeFilter,
                               ArApAgingBucket agingBucket,
                               int alertThresholdDays,
                               LocalDate fromDate,
                               LocalDate toDate) {
        LocalDate effectiveAsOf = asOfDate != null ? asOfDate : LocalDate.now();
        String normalizedType = reportType == null ? "" : reportType.trim().toLowerCase(Locale.ROOT);
        ExportTable table = switch (normalizedType) {
            case "receivables-aging" -> buildPartyAgingTable(
                    organizationId, ArApPartyType.CUSTOMER, effectiveAsOf, search, overdueOnly, false);
            case "payables-aging" -> buildPartyAgingTable(
                    organizationId, ArApPartyType.SUPPLIER, effectiveAsOf, search, overdueOnly, msmeOnly);
            case "outstanding-documents" -> buildOutstandingDocumentsTable(
                    organizationId, partyType, partyId, effectiveAsOf, search, overdueOnly, msmeOnly, agingBucket);
            case "msme-suppliers" -> buildMsmeTable(
                    organizationId, effectiveAsOf, msmeFilter, overdueOnly, alertThresholdDays, search);
            case "party-statement" -> buildPartyStatementTable(
                    organizationId, partyType, partyId, fromDate, toDate != null ? toDate : effectiveAsOf);
            default -> throw new IllegalArgumentException(
                    "Unsupported AR/AP reportType: " + reportType
                            + ". Supported: receivables-aging, payables-aging, outstanding-documents, msme-suppliers, party-statement");
        };

        return switch (format) {
            case CSV -> renderCsv(table);
            case XLSX -> renderXlsx(table);
            case PDF -> renderPdf(table);
        };
    }

    private ExportTable buildPartyStatementTable(UUID orgId,
                                                 ArApPartyType partyType,
                                                 UUID partyId,
                                                 LocalDate fromDate,
                                                 LocalDate toDate) {
        ArApAccountStatementDto stmt = reportService.getAccountStatement(orgId, partyType, partyId, fromDate, toDate);
        enforceRowLimit(stmt.lines().size());
        String currency = stmt.currency();
        List<String> headers = List.of(
                "Date", "Type", "Reference #", "Description",
                "Debit (" + currency + ")", "Credit (" + currency + ")", "Running Balance (" + currency + ")");
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of(
                fromDate != null ? fromDate.toString() : "",
                "OPENING_BALANCE", "", "Opening Balance",
                "", "", bd(stmt.openingBalance())));
        for (ArApStatementLineDto line : stmt.lines()) {
            rows.add(List.of(
                    String.valueOf(line.transactionDate()), s(line.entryType()),
                    s(line.referenceNumber()), s(line.description()),
                    bd(line.debitAmount()), bd(line.creditAmount()), bd(line.runningBalance())));
        }
        rows.add(List.of(
                "CLOSING_BALANCE", "", "", "Total / Closing Balance",
                bd(stmt.totalDebits()), bd(stmt.totalCredits()), bd(stmt.closingBalance())));

        String title = "Party Account Statement - " + s(stmt.partyName()) + " (" + s(stmt.partyCode()) + ")";
        String subtitle = "Generated on: " + LocalDate.now() + " | Currency: " + currency
                + " | Period: " + (fromDate != null ? fromDate : "Inception") + " to " + stmt.toDate()
                + " | Open Docs: " + bd(stmt.totalOutstandingDocuments())
                + " | Unallocated Advances: " + bd(stmt.unallocatedAdvances())
                + " | Available Credit Notes: " + bd(stmt.availableCreditNotes());
        return new ExportTable(title, subtitle, headers, rows);
    }

    private ExportTable buildPartyAgingTable(UUID orgId,
                                             ArApPartyType partyType,
                                             LocalDate asOfDate,
                                             String search,
                                             boolean overdueOnly,
                                             boolean msmeOnly) {
        ArApAgingSummaryDto summary = partyType == ArApPartyType.CUSTOMER
                ? reportService.getReceivablesSummary(orgId, asOfDate)
                : reportService.getPayablesSummary(orgId, asOfDate);
        String currency = summary.currency();

        List<String> headers = List.of(
                "Party Code", "Party Name", "MSME", "Udyam #",
                "Total Outstanding (" + currency + ")", "Total Overdue (" + currency + ")",
                "Current (" + currency + ")", "1-30 Days (" + currency + ")",
                "31-60 Days (" + currency + ")", "61-90 Days (" + currency + ")",
                "90+ Days (" + currency + ")", "Open Docs", "Max Days Overdue");

        List<List<String>> rows = new ArrayList<>();
        BigDecimal sumOut = BigDecimal.ZERO;
        BigDecimal sumOverdue = BigDecimal.ZERO;
        BigDecimal sumCurrent = BigDecimal.ZERO;
        BigDecimal sum1To30 = BigDecimal.ZERO;
        BigDecimal sum31To60 = BigDecimal.ZERO;
        BigDecimal sum61To90 = BigDecimal.ZERO;
        BigDecimal sumOver90 = BigDecimal.ZERO;
        long sumDocs = 0;

        int page = 0;
        while (true) {
            PaginatedResponse<ArApPartyAgingRowDto> res = partyType == ArApPartyType.CUSTOMER
                    ? reportService.getCustomerAging(orgId, asOfDate, search, overdueOnly, page, BATCH_PAGE_SIZE)
                    : reportService.getSupplierAging(orgId, asOfDate, search, overdueOnly, msmeOnly, page, BATCH_PAGE_SIZE);
            enforceRowLimit(res.getTotalElements());
            for (ArApPartyAgingRowDto r : res.getContent()) {
                rows.add(List.of(
                        s(r.partyCode()), s(r.partyName()), r.isMsme() ? "YES" : "NO", s(r.msmeUdyamNumber()),
                        bd(r.totalOutstanding()), bd(r.totalOverdue()),
                        bd(r.currentAmount()), bd(r.days1To30Amount()),
                        bd(r.days31To60Amount()), bd(r.days61To90Amount()),
                        bd(r.daysOver90Amount()), String.valueOf(r.openDocumentCount()),
                        String.valueOf(r.maxDaysOverdue())));
                sumOut = sumOut.add(r.totalOutstanding());
                sumOverdue = sumOverdue.add(r.totalOverdue());
                sumCurrent = sumCurrent.add(r.currentAmount());
                sum1To30 = sum1To30.add(r.days1To30Amount());
                sum31To60 = sum31To60.add(r.days31To60Amount());
                sum61To90 = sum61To90.add(r.days61To90Amount());
                sumOver90 = sumOver90.add(r.daysOver90Amount());
                sumDocs += r.openDocumentCount();
            }
            if (res.isLast() || res.getContent().isEmpty()) break;
            page++;
        }

        rows.add(List.of(
                "TOTAL", "", "", "",
                bd(sumOut), bd(sumOverdue),
                bd(sumCurrent), bd(sum1To30),
                bd(sum31To60), bd(sum61To90),
                bd(sumOver90), String.valueOf(sumDocs), ""));

        String title = (partyType == ArApPartyType.CUSTOMER ? "Receivables Aging Report" : "Payables Aging Report")
                + " (As of " + asOfDate + ", Currency: " + currency + ")";
        String subtitle = "Generated on: " + LocalDate.now() + " | Currency: " + currency
                + " | Org Summary Total Outstanding: " + bd(summary.totalOutstanding())
                + " | Total Overdue: " + bd(summary.totalOverdue());
        return new ExportTable(title, subtitle, headers, rows);
    }

    private ExportTable buildOutstandingDocumentsTable(UUID orgId,
                                                       ArApPartyType partyType,
                                                       UUID partyId,
                                                       LocalDate asOfDate,
                                                       String search,
                                                       boolean overdueOnly,
                                                       boolean msmeOnly,
                                                       ArApAgingBucket agingBucket) {
        ArApPartyType effectiveType = partyType != null ? partyType : ArApPartyType.CUSTOMER;
        ArApAgingSummaryDto summary = effectiveType == ArApPartyType.CUSTOMER
                ? reportService.getReceivablesSummary(orgId, asOfDate)
                : reportService.getPayablesSummary(orgId, asOfDate);
        String currency = summary.currency();

        List<String> headers = List.of(
                "Document #", "Type", "Doc Date", "Effective Due Date", "Party Name",
                "RCM", "Original Amount (" + currency + ")", "Allocated (" + currency + ")",
                "Outstanding (" + currency + ")", "Status", "Days Overdue", "Aging Bucket");

        List<List<String>> rows = new ArrayList<>();
        BigDecimal sumOrig = BigDecimal.ZERO;
        BigDecimal sumAlloc = BigDecimal.ZERO;
        BigDecimal sumOut = BigDecimal.ZERO;

        int page = 0;
        while (true) {
            PaginatedResponse<ArApOutstandingDocumentDto> res = reportService.getOutstandingDocuments(
                    orgId, effectiveType, partyId, asOfDate, search, overdueOnly, msmeOnly, agingBucket, page, BATCH_PAGE_SIZE);
            enforceRowLimit(res.getTotalElements());
            for (ArApOutstandingDocumentDto d : res.getContent()) {
                rows.add(List.of(
                        s(d.documentNumber()), String.valueOf(d.documentType()),
                        String.valueOf(d.documentDate()), String.valueOf(d.effectiveDueDate()),
                        s(d.partyName()), d.reverseCharge() ? "YES" : "NO",
                        bd(d.originalPartyAmount()), bd(d.allocatedAmount()), bd(d.outstandingAmount()),
                        String.valueOf(d.settlementStatus()), String.valueOf(d.daysOverdue()),
                        String.valueOf(d.agingBucket())));
                sumOrig = sumOrig.add(d.originalPartyAmount());
                sumAlloc = sumAlloc.add(d.allocatedAmount());
                sumOut = sumOut.add(d.outstandingAmount());
            }
            if (res.isLast() || res.getContent().isEmpty()) break;
            page++;
        }

        rows.add(List.of(
                "TOTAL", "", "", "", "", "",
                bd(sumOrig), bd(sumAlloc), bd(sumOut), "", "", ""));

        String title = (effectiveType == ArApPartyType.CUSTOMER ? "Outstanding Receivables" : "Outstanding Payables")
                + " Documents (As of " + asOfDate + ", Currency: " + currency + ")";
        String subtitle = "Generated on: " + LocalDate.now() + " | Currency: " + currency
                + " | Filtered Outstanding Total: " + bd(sumOut);
        return new ExportTable(title, subtitle, headers, rows);
    }

    private ExportTable buildMsmeTable(UUID orgId,
                                       LocalDate asOfDate,
                                       String msmeFilter,
                                       boolean overdueOnly,
                                       int alertThresholdDays,
                                       String search) {
        ArApMsmeReportDto first = reportService.getMsmeSupplierReport(
                orgId, asOfDate, msmeFilter, overdueOnly, alertThresholdDays, search, 0, BATCH_PAGE_SIZE);
        String currency = first.currency();

        List<String> headers = List.of(
                "Supplier Code", "Supplier Name", "MSME", "Udyam #", "Metadata Status",
                "Statutory Status", "Outstanding (" + currency + ")", "Overdue (" + currency + ")",
                "Earliest Due Date", "Max Days Overdue", "Info Alert");

        List<List<String>> rows = new ArrayList<>();
        BigDecimal sumOut = BigDecimal.ZERO;
        BigDecimal sumOverdue = BigDecimal.ZERO;

        int page = 0;
        ArApMsmeReportDto current = first;
        while (true) {
            enforceRowLimit(current.suppliers().getTotalElements());
            for (ArApMsmeSupplierRowDto r : current.suppliers().getContent()) {
                rows.add(List.of(
                        s(r.supplierCode()), s(r.supplierName()), r.isMsme() ? "YES" : "NO",
                        s(r.msmeUdyamNumber()), s(r.msmeMetadataStatus()), s(r.statutoryComplianceStatus()),
                        bd(r.totalOutstanding()), bd(r.totalOverdue()),
                        r.earliestDueDate() != null ? r.earliestDueDate().toString() : "",
                        String.valueOf(r.maxDaysOverdue()), r.informationalAlert() ? "ALERT" : "OK"));
                sumOut = sumOut.add(r.totalOutstanding());
                sumOverdue = sumOverdue.add(r.totalOverdue());
            }
            if (current.suppliers().isLast() || current.suppliers().getContent().isEmpty()) break;
            page++;
            current = reportService.getMsmeSupplierReport(
                    orgId, asOfDate, msmeFilter, overdueOnly, alertThresholdDays, search, page, BATCH_PAGE_SIZE);
        }

        rows.add(List.of(
                "TOTAL", "", "", "", "", "",
                bd(sumOut), bd(sumOverdue), "", "", ""));

        String title = "MSME Supplier Outstanding Report (As of " + asOfDate + ", Currency: " + currency + ")";
        String subtitle = "Generated on: " + LocalDate.now() + " | Currency: " + currency
                + " | " + ArApReportService.MSME_STATUTORY_DISCLAIMER;
        return new ExportTable(title, subtitle, headers, rows);
    }

    private static void enforceRowLimit(long totalElements) {
        if (totalElements > MAX_EXPORT_ROWS) {
            throw new IllegalArgumentException(
                    "Export exceeds maximum limit of " + MAX_EXPORT_ROWS + " rows (" + totalElements + " found); please narrow your filters.");
        }
    }

    public static String escapeSpreadsheetFormula(String val) {
        if (val == null) return "";
        if (!val.isEmpty()) {
            char first = val.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                return "'" + val;
            }
        }
        return val;
    }

    private static String escapeCsv(String val) {
        String safe = escapeSpreadsheetFormula(val);
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }

    private static byte[] renderCsv(ExportTable table) {
        StringBuilder sb = new StringBuilder();
        sb.append(escapeCsv(table.title())).append("\r\n");
        sb.append(escapeCsv(table.subtitle())).append("\r\n");
        sb.append(table.headers().stream().map(ArApExportService::escapeCsv).collect(java.util.stream.Collectors.joining(","))).append("\r\n");
        for (List<String> row : table.rows()) {
            sb.append(row.stream().map(ArApExportService::escapeCsv).collect(java.util.stream.Collectors.joining(","))).append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] renderXlsx(ExportTable table) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Report");
            org.apache.poi.ss.usermodel.Font headerFont = wb.createFont();
            headerFont.setBold(true);
            CellStyle headerStyle = wb.createCellStyle();
            headerStyle.setFont(headerFont);

            Row titleRow = sheet.createRow(0);
            titleRow.createCell(0).setCellValue(escapeSpreadsheetFormula(table.title()));
            Row subRow = sheet.createRow(1);
            subRow.createCell(0).setCellValue(escapeSpreadsheetFormula(table.subtitle()));

            Row headerRow = sheet.createRow(2);
            for (int i = 0; i < table.headers().size(); i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(escapeSpreadsheetFormula(table.headers().get(i)));
                cell.setCellStyle(headerStyle);
            }
            for (int rIdx = 0; rIdx < table.rows().size(); rIdx++) {
                Row row = sheet.createRow(rIdx + 3);
                List<String> cols = table.rows().get(rIdx);
                for (int cIdx = 0; cIdx < cols.size(); cIdx++) {
                    row.createCell(cIdx).setCellValue(escapeSpreadsheetFormula(cols.get(cIdx)));
                }
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate XLSX export", e);
        }
    }

    private static byte[] renderPdf(ExportTable table) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 24, 24, 24, 24);
            PdfWriter.getInstance(doc, out);
            doc.open();
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, new Color(255, 102, 0));
            Paragraph title = new Paragraph(table.title(), titleFont);
            title.setSpacingAfter(4f);
            doc.add(title);

            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.DARK_GRAY);
            Paragraph sub = new Paragraph(table.subtitle(), subFont);
            sub.setSpacingAfter(8f);
            doc.add(sub);

            PdfPTable pdfTable = new PdfPTable(table.headers().size());
            pdfTable.setWidthPercentage(100);
            Font hdrFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 7, Color.BLACK);
            for (String h : table.headers()) {
                PdfPCell cell = new PdfPCell(new Phrase(h, hdrFont));
                cell.setBackgroundColor(new Color(255, 102, 0));
                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                cell.setPadding(4f);
                pdfTable.addCell(cell);
            }
            for (List<String> row : table.rows()) {
                for (String val : row) {
                    PdfPCell cell = new PdfPCell(new Phrase(val, cellFont));
                    cell.setPadding(3f);
                    pdfTable.addCell(cell);
                }
            }
            doc.add(pdfTable);
            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate PDF export", e);
        }
    }

    private static String s(String v) {
        return v != null ? v : "";
    }

    private static String bd(BigDecimal v) {
        return v != null ? v.toPlainString() : "0.0000";
    }

    private record ExportTable(String title, String subtitle, List<String> headers, List<List<String>> rows) {}
}
