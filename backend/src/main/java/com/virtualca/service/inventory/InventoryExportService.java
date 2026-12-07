package com.virtualca.service.inventory;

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
import com.virtualca.dto.inventory.report.PurchaseSalesItemSummaryDto;
import com.virtualca.dto.inventory.report.StockLedgerResponse;
import com.virtualca.dto.inventory.report.StockLedgerResponse.StockLedgerEntryDto;
import com.virtualca.dto.inventory.report.StockSummaryRowDto;
import com.virtualca.dto.inventory.report.StockValuationResponse;
import com.virtualca.dto.inventory.report.StockValuationResponse.StockValuationRowDto;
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
public class InventoryExportService {

    public static final int MAX_EXPORT_ROWS = 10_000;
    private static final int BATCH_PAGE_SIZE = 100;

    private final InventoryReportService reportService;

    public InventoryExportService(InventoryReportService reportService) {
        this.reportService = reportService;
    }

    @Transactional(readOnly = true)
    public byte[] exportReport(UUID organizationId,
                               String reportType,
                               ExportFormat format,
                               UUID warehouseId,
                               UUID categoryId,
                               UUID itemId,
                               String search,
                               LocalDate fromDate,
                               LocalDate toDate,
                               boolean lowStockOnly,
                               boolean outOfStockOnly,
                               boolean negativeOnly) {
        String normalizedType = reportType == null ? "" : reportType.trim().toLowerCase(Locale.ROOT);
        ExportTable table = switch (normalizedType) {
            case "stock-summary" -> buildStockSummaryTable(
                    organizationId, warehouseId, categoryId, search, lowStockOnly, outOfStockOnly, negativeOnly);
            case "stock-ledger" -> buildStockLedgerTable(organizationId, itemId, warehouseId, fromDate, toDate);
            case "valuation" -> buildValuationTable(organizationId, warehouseId, itemId);
            case "purchase-sales-summary" -> buildPurchaseSalesTable(organizationId, fromDate, toDate, itemId, warehouseId);
            default -> throw new IllegalArgumentException(
                    "Unsupported inventory reportType: " + reportType
                            + ". Supported: stock-summary, stock-ledger, valuation, purchase-sales-summary");
        };

        return switch (format) {
            case CSV -> renderCsv(table);
            case XLSX -> renderXlsx(table);
            case PDF -> renderPdf(table);
        };
    }

    private ExportTable buildStockSummaryTable(UUID orgId, UUID whId, UUID catId, String search,
                                               boolean low, boolean out, boolean neg) {
        List<String> headers = List.of("SKU", "Item Name", "Category", "Unit", "Qty On Hand", "Avg Unit Cost (INR)", "Valuation (INR)", "Reorder Level", "Status");
        List<List<String>> rows = new ArrayList<>();
        int page = 0;
        while (true) {
            PaginatedResponse<StockSummaryRowDto> res = reportService.getStockSummary(
                    orgId, whId, catId, search, low, out, neg, page, BATCH_PAGE_SIZE);
            enforceRowLimit(res.getTotalElements());
            for (StockSummaryRowDto r : res.getContent()) {
                rows.add(List.of(
                        s(r.itemSku()), s(r.itemName()), s(r.categoryName()), s(r.baseUnitCode()),
                        bd(r.quantityOnHand()), bd(r.averageUnitCost()), bd(r.stockValuation()),
                        bd(r.reorderLevel()), s(r.stockStatus())));
            }
            if (res.isLast() || res.getContent().isEmpty()) break;
            page++;
        }
        return new ExportTable("Stock Summary Report", headers, rows);
    }

    private ExportTable buildStockLedgerTable(UUID orgId, UUID itemId, UUID whId, LocalDate fromDate, LocalDate toDate) {
        if (itemId == null) {
            throw new IllegalArgumentException("itemId is required when exporting stock-ledger");
        }
        List<String> headers = List.of("Date", "Movement #", "Type", "Warehouse", "Inward Qty", "Outward Qty", "Unit Cost (INR)", "Value (INR)", "Running Qty", "Running Value (INR)");
        List<List<String>> rows = new ArrayList<>();
        String title = "Stock Ledger";
        int page = 0;
        while (true) {
            StockLedgerResponse res = reportService.getStockLedger(orgId, itemId, whId, fromDate, toDate, page, BATCH_PAGE_SIZE);
            if (page == 0) {
                title = "Stock Ledger - " + s(res.itemSku()) + " " + s(res.itemName());
            }
            enforceRowLimit(res.entries().getTotalElements());
            for (StockLedgerEntryDto e : res.entries().getContent()) {
                rows.add(List.of(
                        String.valueOf(e.movementDate()), s(e.movementNumber()), s(e.movementType()), s(e.warehouseCode()),
                        bd(e.inwardQuantity()), bd(e.outwardQuantity()), bd(e.unitCost()), bd(e.movementValue()),
                        bd(e.runningQuantity()), bd(e.runningValue())));
            }
            if (res.entries().isLast() || res.entries().getContent().isEmpty()) break;
            page++;
        }
        return new ExportTable(title, headers, rows);
    }

    private ExportTable buildValuationTable(UUID orgId, UUID whId, UUID itemId) {
        List<String> headers = List.of("SKU", "Item Name", "Warehouse", "Unit", "Qty On Hand", "Avg Unit Cost (INR)", "Balance Value (INR)", "FIFO Layer Value (INR)", "Discrepancy (INR)");
        List<List<String>> rows = new ArrayList<>();
        int page = 0;
        while (true) {
            StockValuationResponse res = reportService.getStockValuation(orgId, whId, itemId, page, BATCH_PAGE_SIZE);
            enforceRowLimit(res.items().getTotalElements());
            for (StockValuationRowDto r : res.items().getContent()) {
                rows.add(List.of(
                        s(r.itemSku()), s(r.itemName()), s(r.warehouseCode()), s(r.baseUnitCode()),
                        bd(r.quantityOnHand()), bd(r.averageUnitCost()), bd(r.balanceTotalValue()),
                        r.fifoLayerTotalValue() != null ? bd(r.fifoLayerTotalValue()) : "",
                        r.layerDiscrepancy() != null ? bd(r.layerDiscrepancy()) : ""));
            }
            if (res.items().isLast() || res.items().getContent().isEmpty()) break;
            page++;
        }
        return new ExportTable("Current Stock Valuation Report", headers, rows);
    }

    private ExportTable buildPurchaseSalesTable(UUID orgId, LocalDate fromDate, LocalDate toDate, UUID itemId, UUID whId) {
        List<String> headers = List.of("SKU", "Item Name", "Unit", "Purchased Qty", "Purchased Value (INR)", "Purchase Return Qty", "Sold Qty", "Sold COGS Value (INR)", "Sales Return Qty", "Net Qty", "Net Value (INR)");
        List<List<String>> rows = new ArrayList<>();
        int page = 0;
        while (true) {
            PaginatedResponse<PurchaseSalesItemSummaryDto> res = reportService.getPurchaseSalesSummary(
                    orgId, fromDate, toDate, itemId, whId, page, BATCH_PAGE_SIZE);
            enforceRowLimit(res.getTotalElements());
            for (PurchaseSalesItemSummaryDto r : res.getContent()) {
                rows.add(List.of(
                        s(r.itemSku()), s(r.itemName()), s(r.baseUnitCode()),
                        bd(r.purchaseReceiptQty()), bd(r.purchaseReceiptValue()), bd(r.purchaseReturnQty()),
                        bd(r.salesIssueQty()), bd(r.salesIssueValue()), bd(r.salesReturnQty()),
                        bd(r.netQuantityMovement()), bd(r.netValueMovement())));
            }
            if (res.isLast() || res.getContent().isEmpty()) break;
            page++;
        }
        return new ExportTable("Purchase & Sales Item Summary", headers, rows);
    }

    private static void enforceRowLimit(long totalElements) {
        if (totalElements > MAX_EXPORT_ROWS) {
            throw new IllegalArgumentException(
                    "Export exceeds maximum limit of " + MAX_EXPORT_ROWS + " rows (" + totalElements + " found); please narrow your filters.");
        }
    }

    private static byte[] renderCsv(ExportTable table) {
        StringBuilder sb = new StringBuilder();
        sb.append(table.headers().stream().map(InventoryExportService::escapeCsv).collect(java.util.stream.Collectors.joining(","))).append("\r\n");
        for (List<String> row : table.rows()) {
            sb.append(row.stream().map(InventoryExportService::escapeCsv).collect(java.util.stream.Collectors.joining(","))).append("\r\n");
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

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < table.headers().size(); i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(table.headers().get(i));
                cell.setCellStyle(headerStyle);
            }
            for (int rIdx = 0; rIdx < table.rows().size(); rIdx++) {
                Row row = sheet.createRow(rIdx + 1);
                List<String> cols = table.rows().get(rIdx);
                for (int cIdx = 0; cIdx < cols.size(); cIdx++) {
                    row.createCell(cIdx).setCellValue(cols.get(cIdx));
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
            title.setSpacingAfter(8f);
            doc.add(title);

            PdfPTable pdfTable = new PdfPTable(table.headers().size());
            pdfTable.setWidthPercentage(100);
            Font hdrFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);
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

    private static String escapeCsv(String val) {
        if (val == null) return "";
        String safe = val;
        if (!safe.isEmpty() && (safe.charAt(0) == '=' || safe.charAt(0) == '+' || safe.charAt(0) == '-' || safe.charAt(0) == '@')) {
            safe = "'" + safe;
        }
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }

    private static String s(String v) {
        return v != null ? v : "";
    }

    private static String bd(BigDecimal v) {
        return v != null ? v.toPlainString() : "0";
    }

    private record ExportTable(String title, List<String> headers, List<List<String>> rows) {}
}
