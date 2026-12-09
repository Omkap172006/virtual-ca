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
import com.virtualca.dto.accounting.banking.*;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

@Service
public class BankingExportService {

    public static final int MAX_EXPORT_ROWS = 10_000;
    private static final int BATCH_PAGE_SIZE = 100;

    private final BankingReportService reportService;
    private final OrganizationRepository organizationRepository;

    public BankingExportService(BankingReportService reportService, OrganizationRepository organizationRepository) {
        this.reportService = reportService;
        this.organizationRepository = organizationRepository;
    }

    @Transactional(readOnly = true)
    public byte[] exportActivityReport(
            UUID organizationId, UUID bankAccountId, LocalDate fromDate, LocalDate toDate, ExportFormat format) {
        BankAccountActivityReportResponse act = reportService.getBankAccountActivity(organizationId, bankAccountId, fromDate, toDate);
        String orgName = resolveOrgName(organizationId);
        List<String> headers = List.of("Metric", "Amount / Count");
        List<List<String>> rows = List.of(
                List.of("Bank Account", act.getBankName() + " (" + act.getAccountNumberMasked() + ")"),
                List.of("Ledger Account", (act.getLedgerAccountCode() != null ? act.getLedgerAccountCode() + " - " : "") + act.getLedgerAccountName()),
                List.of("Period", act.getFromDate() + " to " + act.getToDate()),
                List.of("Opening Book Balance", fmt(act.getOpeningBookBalance())),
                List.of("Book Debits", fmt(act.getBookDebits())),
                List.of("Book Credits", fmt(act.getBookCredits())),
                List.of("Closing Book Balance", fmt(act.getClosingBookBalance())),
                List.of("Statement Transaction Count", String.valueOf(act.getStatementTransactionCount())),
                List.of("Statement Credits", fmt(act.getStatementCredits())),
                List.of("Statement Debits", fmt(act.getStatementDebits())),
                List.of("Matched Statement Amount", fmt(act.getMatchedStatementAmount())),
                List.of("Unmatched Statement Amount", fmt(act.getUnmatchedStatementAmount()))
        );
        return render(format, orgName, "Bank Account Activity Report",
                act.getBankName() + " (" + act.getAccountNumberMasked() + ") | " + act.getFromDate() + " to " + act.getToDate(),
                headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportTransactionRegister(
            UUID organizationId,
            UUID bankAccountId,
            UUID importBatchId,
            BankTransactionDirection direction,
            BankTransactionStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            String search,
            ExportFormat format) {
        List<BankStatementTransactionResponse> items = collectBoundedPages(page ->
                reportService.getTransactionRegisterReport(
                        organizationId, bankAccountId, importBatchId, direction, status, fromDate, toDate, search, page, BATCH_PAGE_SIZE));
        String orgName = resolveOrgName(organizationId);
        List<String> headers = List.of("Date", "Direction", "Reference", "Description", "Amount", "Matched", "Status");
        List<List<String>> rows = items.stream().map(t -> List.of(
                String.valueOf(t.transactionDate()),
                String.valueOf(t.direction()),
                safeStr(t.referenceNumber()),
                safeStr(t.description()),
                fmt(t.amount()),
                fmt(t.matchedAmount()),
                String.valueOf(t.status())
        )).toList();
        return render(format, orgName, "Bank Transaction Register",
                "Filters: dir=" + (direction != null ? direction : "ALL") + ", status=" + (status != null ? status : "ALL"),
                headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportReconciliationHistory(UUID organizationId, UUID bankAccountId, ExportFormat format) {
        List<BankReconciliationResponse> items = collectBoundedPages(page ->
                reportService.getReconciliationHistoryReport(organizationId, bankAccountId, page, BATCH_PAGE_SIZE));
        String orgName = resolveOrgName(organizationId);
        List<String> headers = List.of("As-of Date", "Bank Account", "Statement Closing", "Book Balance", "Difference", "Status");
        List<List<String>> rows = items.stream().map(r -> List.of(
                String.valueOf(r.getAsOfDate()),
                safeStr(r.getBankName()) + " (" + safeStr(r.getAccountNumberMasked()) + ")",
                fmt(r.getStatementClosingBalance()),
                fmt(r.getBookBalance()),
                fmt(r.getDifferenceAmount()),
                String.valueOf(r.getStatus())
        )).toList();
        return render(format, orgName, "Bank Reconciliation History Report",
                "Generated on " + LocalDate.now(), headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportReconciliationDetail(UUID organizationId, UUID reconciliationId, ExportFormat format) {
        BankReconciliationResponse detail = reportService.getReconciliationDetailReport(organizationId, reconciliationId);
        String orgName = resolveOrgName(organizationId);
        List<String> headers = List.of("Classification", "Date", "Direction", "Original Amount", "Reconciled/Unmatched", "Reference", "Description");
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of("SUMMARY", String.valueOf(detail.getAsOfDate()), "STMT_CLOSING", fmt(detail.getStatementClosingBalance()), fmt(detail.getAdjustedStatementBalance()), String.valueOf(detail.getStatus()), "Book: " + fmt(detail.getBookBalance()) + " | Diff: " + fmt(detail.getDifferenceAmount())));
        for (BankReconciliationItemResponse i : detail.getItems()) {
            rows.add(List.of(
                    String.valueOf(i.getClassification()),
                    String.valueOf(i.getItemDate()),
                    String.valueOf(i.getDirection()),
                    fmt(i.getOriginalAmount()),
                    fmt(i.getReconciledAmount()),
                    safeStr(i.getReferenceNumber()),
                    safeStr(i.getDescription())
            ));
        }
        return render(format, orgName, "Bank Reconciliation Detail Report",
                safeStr(detail.getBankName()) + " (" + safeStr(detail.getAccountNumberMasked()) + ") | As of " + detail.getAsOfDate(),
                headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportAdjustmentHistory(
            UUID organizationId,
            UUID bankAccountId,
            BankAdjustmentStatus status,
            BankAdjustmentCategory category,
            LocalDate fromDate,
            LocalDate toDate,
            ExportFormat format) {
        List<BankAdjustmentResponse> items = collectBoundedPages(page ->
                reportService.getAdjustmentHistoryReport(organizationId, bankAccountId, status, category, fromDate, toDate, page, BATCH_PAGE_SIZE));
        String orgName = resolveOrgName(organizationId);
        List<String> headers = List.of("Date", "Voucher", "Category", "Counterpart Account", "Direction", "Amount", "Status", "Reversal Reason");
        List<List<String>> rows = items.stream().map(a -> List.of(
                String.valueOf(a.getTransactionDate()),
                safeStr(a.getVoucherNumber()),
                String.valueOf(a.getCategory()),
                (a.getCounterpartAccountCode() != null ? a.getCounterpartAccountCode() + " - " : "") + safeStr(a.getCounterpartAccountName()),
                String.valueOf(a.getDirection()),
                fmt(a.getAmount()),
                String.valueOf(a.getStatus()),
                safeStr(a.getReversalReason())
        )).toList();
        return render(format, orgName, "Bank Adjustment History Report",
                "Filters: status=" + (status != null ? status : "ALL") + ", category=" + (category != null ? category : "ALL"),
                headers, rows);
    }

    @FunctionalInterface
    private interface PageFetcher<T> {
        PaginatedResponse<T> fetch(int page);
    }

    private <T> List<T> collectBoundedPages(PageFetcher<T> fetcher) {
        List<T> all = new ArrayList<>();
        int page = 0;
        while (all.size() < MAX_EXPORT_ROWS) {
            PaginatedResponse<T> batch = fetcher.fetch(page);
            if (batch.getContent().isEmpty()) break;
            for (T item : batch.getContent()) {
                all.add(item);
                if (all.size() >= MAX_EXPORT_ROWS) break;
            }
            if (batch.isLast()) break;
            page++;
        }
        return all;
    }

    private byte[] render(ExportFormat format, String orgName, String title, String subtitle, List<String> headers, List<List<String>> rows) {
        return switch (format) {
            case CSV -> renderCsv(orgName, title, subtitle, headers, rows);
            case XLSX -> renderXlsx(orgName, title, subtitle, headers, rows);
            case PDF -> renderPdf(orgName, title, subtitle, headers, rows);
        };
    }

    private byte[] renderCsv(String orgName, String title, String subtitle, List<String> headers, List<List<String>> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append(csvCell(title)).append("\n");
        sb.append("Organization,").append(csvCell(orgName)).append("\n");
        sb.append("Details,").append(csvCell(subtitle)).append("\n");
        sb.append("Generated,").append(LocalDate.now()).append("\n\n");
        for (int i = 0; i < headers.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(csvCell(headers.get(i)));
        }
        sb.append("\n");
        for (List<String> row : rows) {
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(csvCell(row.get(i)));
            }
            sb.append("\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private byte[] renderXlsx(String orgName, String title, String subtitle, List<String> headers, List<List<String>> rows) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Report");
            CellStyle headerStyle = wb.createCellStyle();
            org.apache.poi.ss.usermodel.Font hFont = wb.createFont();
            hFont.setBold(true);
            headerStyle.setFont(hFont);

            Row r0 = sheet.createRow(0);
            r0.createCell(0).setCellValue(escapeFormula(title));
            Row r1 = sheet.createRow(1);
            r1.createCell(0).setCellValue(escapeFormula(orgName + " | " + subtitle + " | Generated: " + LocalDate.now()));

            Row hRow = sheet.createRow(3);
            for (int i = 0; i < headers.size(); i++) {
                Cell c = hRow.createCell(i);
                c.setCellValue(escapeFormula(headers.get(i)));
                c.setCellStyle(headerStyle);
            }

            int rowIdx = 4;
            for (List<String> row : rows) {
                Row xRow = sheet.createRow(rowIdx++);
                for (int i = 0; i < row.size(); i++) {
                    xRow.createCell(i).setCellValue(escapeFormula(row.get(i)));
                }
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate XLSX report", ex);
        }
    }

    private byte[] renderPdf(String orgName, String title, String subtitle, List<String> headers, List<List<String>> rows) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 24, 24, 24, 24);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, new Color(255, 102, 0));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
            Font hFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);

            doc.add(new Paragraph(title, titleFont));
            doc.add(new Paragraph(orgName + " | " + subtitle + " | Generated: " + LocalDate.now(), subFont));
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(headers.size());
            table.setWidthPercentage(100);
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, hFont));
                cell.setBackgroundColor(new Color(255, 102, 0));
                cell.setPadding(5);
                table.addCell(cell);
            }
            for (List<String> row : rows) {
                for (String val : row) {
                    PdfPCell cell = new PdfPCell(new Phrase(val != null ? val : "", cellFont));
                    cell.setHorizontalAlignment(Element.ALIGN_LEFT);
                    cell.setPadding(4);
                    table.addCell(cell);
                }
            }
            doc.add(table);
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate PDF report", ex);
        }
    }

    private String resolveOrgName(UUID organizationId) {
        return organizationRepository.findById(organizationId)
                .map(Organization::getBusinessName)
                .orElse("Organization");
    }

    public static String escapeFormula(String raw) {
        if (raw == null) return "";
        if (!raw.isEmpty()) {
            char first = raw.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                return "'" + raw;
            }
        }
        return raw;
    }

    private static String csvCell(String raw) {
        String escaped = escapeFormula(raw);
        return "\"" + escaped.replace("\"", "\"\"") + "\"";
    }

    private static String fmt(BigDecimal val) {
        if (val == null) return "0.00";
        return val.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String safeStr(String s) {
        return s != null ? s : "";
    }
}
