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
import com.virtualca.dto.accounting.fixedassets.*;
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
import java.util.function.IntFunction;

@Service
public class FixedAssetExportService {

    public static final int MAX_EXPORT_ROWS = 10_000;
    private static final int BATCH_SIZE = 100;

    private final FixedAssetReportService reportService;
    private final OrganizationRepository organizationRepository;

    public FixedAssetExportService(FixedAssetReportService reportService, OrganizationRepository organizationRepository) {
        this.reportService = reportService;
        this.organizationRepository = organizationRepository;
    }

    @Transactional(readOnly = true)
    public byte[] exportRegister(
            UUID orgId, UUID categoryId, FixedAssetStatus status, LocalDate fromDate, LocalDate toDate,
            String search, String sortBy, String sortDir, ExportFormat format) {
        Organization org = resolveOrg(orgId);
        List<FixedAssetResponse> items = collectBounded(p ->
                reportService.getRegisterReport(orgId, categoryId, status, fromDate, toDate, search, sortBy, sortDir, p, BATCH_SIZE));
        List<String> headers = List.of("Asset Code", "Name", "Category", "Method", "Life (Mo)", "Cost", "Residual", "Accum. Depr.", "NBV", "Status");
        List<List<String>> rows = items.stream().map(a -> List.of(
                safeStr(a.getAssetCode()),
                safeStr(a.getName()),
                safeStr(a.getCategoryName()),
                String.valueOf(a.getDepreciationMethod()),
                String.valueOf(a.getUsefulLifeMonths()),
                fmt(a.getCost()),
                fmt(a.getResidualValue()),
                fmt(a.getAccumulatedDepreciation()),
                fmt(a.getNetBookValue()),
                String.valueOf(a.getStatus())
        )).toList();
        return render(format, org, "Fixed Asset Register", dateSubtitle(fromDate, toDate), headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportDepreciation(
            UUID orgId, UUID assetId, UUID categoryId, DepreciationScheduleStatus status,
            LocalDate fromDate, LocalDate toDate, ExportFormat format) {
        Organization org = resolveOrg(orgId);
        List<FixedAssetDepreciationReportItem> items = collectBounded(p ->
                reportService.getDepreciationReport(orgId, assetId, categoryId, status, fromDate, toDate, p, BATCH_SIZE));
        List<String> headers = List.of("Asset Code", "Asset Name", "Period #", "Start Date", "End Date", "Method", "Scheduled", "Posted", "Remaining NBV", "Status", "Journal Ref");
        List<List<String>> rows = items.stream().map(d -> List.of(
                safeStr(d.getAssetCode()),
                safeStr(d.getAssetName()),
                String.valueOf(d.getPeriodNumber()),
                String.valueOf(d.getPeriodStartDate()),
                String.valueOf(d.getPeriodEndDate()),
                String.valueOf(d.getMethod()),
                fmt(d.getScheduledAmount()),
                fmt(d.getPostedAmount()),
                fmt(d.getRemainingBookValue()),
                String.valueOf(d.getStatus()),
                safeStr(d.getJournalEntryNumber())
        )).toList();
        return render(format, org, "Fixed Asset Depreciation Report", dateSubtitle(fromDate, toDate), headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportMovements(
            UUID orgId, UUID assetId, String movementType, LocalDate fromDate, LocalDate toDate, ExportFormat format) {
        Organization org = resolveOrg(orgId);
        List<FixedAssetMovementReportItem> items = collectBounded(p ->
                reportService.getMovementReport(orgId, assetId, movementType, fromDate, toDate, p, BATCH_SIZE));
        List<String> headers = List.of("Date", "Movement Type", "Asset Code", "Asset Name", "Amount", "Status", "Journal Ref", "Description");
        List<List<String>> rows = items.stream().map(m -> List.of(
                String.valueOf(m.getTransactionDate()),
                safeStr(m.getMovementType()),
                safeStr(m.getAssetCode()),
                safeStr(m.getAssetName()),
                fmt(m.getAmount()),
                safeStr(m.getStatus()),
                safeStr(m.getJournalEntryNumber()),
                safeStr(m.getDescription())
        )).toList();
        return render(format, org, "Fixed Asset Movement Report", dateSubtitle(fromDate, toDate), headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportDisposals(
            UUID orgId, DisposalType disposalType, DisposalStatus status, LocalDate fromDate, LocalDate toDate, ExportFormat format) {
        Organization org = resolveOrg(orgId);
        List<FixedAssetDisposalResponse> items = collectBounded(p ->
                reportService.getDisposalReport(orgId, disposalType, status, fromDate, toDate, p, BATCH_SIZE));
        List<String> headers = List.of("Date", "Type", "Asset Code", "Asset Name", "Cost", "Accum. Depr.", "NBV", "Proceeds", "Gain/Loss", "Status", "Journal Ref");
        List<List<String>> rows = items.stream().map(d -> List.of(
                String.valueOf(d.getDisposalDate()),
                String.valueOf(d.getDisposalType()),
                safeStr(d.getAssetCode()),
                safeStr(d.getAssetName()),
                fmt(d.getAssetCost()),
                fmt(d.getAccumulatedDepreciation()),
                fmt(d.getNetBookValue()),
                fmt(d.getProceedsAmount()),
                fmt(d.getGainLossAmount()),
                String.valueOf(d.getStatus()),
                safeStr(d.getJournalEntryNumber())
        )).toList();
        return render(format, org, "Fixed Asset Disposal & Write-off Report", dateSubtitle(fromDate, toDate), headers, rows);
    }

    private <T> List<T> collectBounded(IntFunction<PaginatedResponse<T>> fetcher) {
        List<T> all = new ArrayList<>();
        int page = 0;
        while (all.size() < MAX_EXPORT_ROWS) {
            PaginatedResponse<T> resp = fetcher.apply(page);
            if (resp.getContent() == null || resp.getContent().isEmpty()) break;
            for (T item : resp.getContent()) {
                all.add(item);
                if (all.size() >= MAX_EXPORT_ROWS) break;
            }
            if (resp.isLast()) break;
            page++;
        }
        return all;
    }

    private byte[] render(ExportFormat format, Organization org, String title, String subtitle, List<String> headers, List<List<String>> rows) {
        String orgName = org != null ? org.getBusinessName() : "Organization";
        String currency = org != null && org.getCurrency() != null ? org.getCurrency() : "INR";
        String meta = orgName + " | Currency: " + currency + " | " + subtitle + " | Generated: " + LocalDate.now();
        return switch (format) {
            case CSV -> renderCsv(title, meta, headers, rows);
            case XLSX -> renderXlsx(title, meta, headers, rows);
            case PDF -> renderPdf(title, meta, headers, rows);
        };
    }

    private byte[] renderCsv(String title, String meta, List<String> headers, List<List<String>> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append(csvCell(title)).append("\n");
        sb.append(csvCell(meta)).append("\n");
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

    private byte[] renderXlsx(String title, String meta, List<String> headers, List<List<String>> rows) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("FixedAssetsReport");
            CellStyle headerStyle = wb.createCellStyle();
            org.apache.poi.ss.usermodel.Font hFont = wb.createFont();
            hFont.setBold(true);
            headerStyle.setFont(hFont);

            sheet.createRow(0).createCell(0).setCellValue(escapeFormula(title));
            sheet.createRow(1).createCell(0).setCellValue(escapeFormula(meta));

            Row hRow = sheet.createRow(3);
            for (int i = 0; i < headers.size(); i++) {
                Cell c = hRow.createCell(i);
                c.setCellValue(escapeFormula(headers.get(i)));
                c.setCellStyle(headerStyle);
            }

            int idx = 4;
            for (List<String> row : rows) {
                Row xRow = sheet.createRow(idx++);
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

    private byte[] renderPdf(String title, String meta, List<String> headers, List<List<String>> rows) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 24, 24, 24, 24);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, new Color(255, 102, 0));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
            Font hFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);

            doc.add(new Paragraph(title, titleFont));
            doc.add(new Paragraph(meta, subFont));
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(headers.size());
            table.setWidthPercentage(100);
            table.setHeaderRows(1); // Repeat header row on page breaks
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

    private Organization resolveOrg(UUID orgId) {
        return organizationRepository.findById(orgId).orElse(null);
    }

    private static String dateSubtitle(LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null && toDate == null) return "All Dates";
        return (fromDate != null ? fromDate : "Start") + " to " + (toDate != null ? toDate : "Present");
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
        return "\"" + escapeFormula(raw).replace("\"", "\"\"") + "\"";
    }

    private static String fmt(BigDecimal val) {
        if (val == null) return "0.00";
        return val.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String safeStr(String s) {
        return s != null ? s : "";
    }
}
