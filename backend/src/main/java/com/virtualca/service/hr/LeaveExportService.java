package com.virtualca.service.hr;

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
import com.virtualca.model.Organization;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class LeaveExportService {

    private final LeaveReportService reportService;
    private final OrganizationRepository organizationRepository;

    public LeaveExportService(LeaveReportService reportService, OrganizationRepository organizationRepository) {
        this.reportService = reportService;
        this.organizationRepository = organizationRepository;
    }

    @Transactional(readOnly = true)
    public byte[] exportBalanceSummary(UUID orgId, int leaveYear, UUID deptId, UUID leaveTypeId, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        List<Map<String, Object>> items = reportService.getBalanceSummary(orgId, leaveYear, deptId, leaveTypeId);
        List<String> headers = List.of("Code", "Leave Type", "Employees", "Opening", "Accrued", "Used", "Pending", "Lapsed", "Available");
        List<List<String>> rows = items.stream().map(m -> List.of(
                s(m.get("leaveTypeCode")), s(m.get("leaveTypeName")), s(m.get("employeeCount")),
                s(m.get("openingDays")), s(m.get("accruedDays")), s(m.get("usedDays")),
                s(m.get("pendingDays")), s(m.get("lapsedDays")), s(m.get("availableDays"))
        )).toList();
        return render(format, org, "Leave Balance Summary", "Year: " + leaveYear, headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportDepartmentUtilization(UUID orgId, LocalDate fromDate, LocalDate toDate, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        List<Map<String, Object>> items = reportService.getDepartmentUtilization(orgId, fromDate, toDate);
        List<String> headers = List.of("Dept Code", "Department", "Employees", "Approved Apps", "Approved Days", "Pending Days");
        List<List<String>> rows = items.stream().map(m -> List.of(
                s(m.get("departmentCode")), s(m.get("departmentName")), s(m.get("employeeCount")),
                s(m.get("approvedCount")), s(m.get("approvedDays")), s(m.get("pendingDays"))
        )).toList();
        return render(format, org, "Department Leave Utilization", "Generated: " + LocalDate.now(), headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportEmployeeUtilization(UUID orgId, LocalDate fromDate, LocalDate toDate, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        List<Map<String, Object>> items = reportService.getEmployeeUtilization(orgId, fromDate, toDate);
        List<String> headers = List.of("Employee Code", "Employee", "Department", "Approved Apps", "Approved Days", "Pending Days");
        List<List<String>> rows = items.stream().map(m -> List.of(
                s(m.get("employeeCode")), s(m.get("employeeName")), s(m.get("departmentName")),
                s(m.get("approvedCount")), s(m.get("approvedDays")), s(m.get("pendingDays"))
        )).toList();
        return render(format, org, "Employee Leave Utilization", "Generated: " + LocalDate.now(), headers, rows);
    }

    private byte[] render(ExportFormat format, Organization org, String title, String subtitle,
                          List<String> headers, List<List<String>> rows) {
        return switch (format) {
            case CSV -> renderCsv(headers, rows);
            case XLSX -> renderXlsx(title, headers, rows);
            case PDF -> renderPdf(org, title, subtitle, headers, rows);
        };
    }

    private byte[] renderCsv(List<String> headers, List<List<String>> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.join(",", headers.stream().map(this::csvEscape).toList())).append("\n");
        for (List<String> row : rows) {
            sb.append(String.join(",", row.stream().map(this::csvEscape).toList())).append("\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private byte[] renderXlsx(String title, List<String> headers, List<List<String>> rows) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(title.replaceAll("[\\\\/?*\\[\\]:]", "_").substring(0, Math.min(title.length(), 30)));
            Row hdr = sheet.createRow(0);
            for (int i = 0; i < headers.size(); i++) hdr.createCell(i).setCellValue(sanitizeFormula(headers.get(i)));
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r + 1);
                List<String> vals = rows.get(r);
                for (int c = 0; c < vals.size(); c++) row.createCell(c).setCellValue(sanitizeFormula(vals.get(c)));
            }
            wb.write(baos);
            return baos.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to render XLSX export", ex);
        }
    }

    private byte[] renderPdf(Organization org, String title, String subtitle, List<String> headers, List<List<String>> rows) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate());
            PdfWriter.getInstance(doc, baos);
            doc.open();
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, new Color(255, 102, 0));
            Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);
            doc.add(new Paragraph((org != null ? org.getBusinessName() + " — " : "") + title, titleFont));
            doc.add(new Paragraph(subtitle, bodyFont));
            doc.add(new Paragraph(" ", bodyFont));
            PdfPTable table = new PdfPTable(headers.size());
            table.setWidthPercentage(100);
            for (String h : headers) addCell(table, h, headFont, true);
            for (List<String> row : rows) for (String val : row) addCell(table, val, bodyFont, false);
            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to render PDF export", ex);
        }
    }

    private void addCell(PdfPTable table, String text, Font font, boolean header) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "", font));
        cell.setPadding(4);
        if (header) {
            cell.setBackgroundColor(new Color(255, 102, 0));
            cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        }
        table.addCell(cell);
    }

    private String csvEscape(String value) {
        return "\"" + sanitizeFormula(value).replace("\"", "\"\"") + "\"";
    }

    public String sanitizeFormula(String value) {
        if (value == null) return "";
        if (!value.isEmpty()) {
            char first = value.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                return "'" + value;
            }
        }
        return value;
    }

    private String s(Object val) { return val != null ? val.toString() : "—"; }
}
