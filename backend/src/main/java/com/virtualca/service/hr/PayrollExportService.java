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
import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.hr.*;
import com.virtualca.model.Organization;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class PayrollExportService {

    public static final int MAX_EXPORT_ROWS = 10_000;
    private static final int BATCH_SIZE = 100;

    private final PayrollReportService reportService;
    private final PayrollReconciliationService reconciliationService;
    private final PayrollDisbursementService disbursementService;
    private final OrganizationRepository organizationRepository;

    public PayrollExportService(PayrollReportService reportService,
                                PayrollReconciliationService reconciliationService,
                                PayrollDisbursementService disbursementService,
                                OrganizationRepository organizationRepository) {
        this.reportService = reportService;
        this.reconciliationService = reconciliationService;
        this.disbursementService = disbursementService;
        this.organizationRepository = organizationRepository;
    }

    @Transactional(readOnly = true)
    public byte[] exportRegister(UUID orgId, UUID runId, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        List<PayrollRegisterRowResponse> rowsAll = new ArrayList<>();
        int page = 0;
        while (rowsAll.size() < MAX_EXPORT_ROWS) {
            PaginatedResponse<PayrollRegisterRowResponse> p = reportService.getRegister(orgId, runId, page++, BATCH_SIZE);
            rowsAll.addAll(p.getContent());
            if (p.isLast() || p.getContent().isEmpty()) break;
        }
        List<String> headers = List.of("Code", "Employee", "Department", "Designation", "Days", "Earnings", "Deductions", "Employer Contrib.", "TDS", "Net Payable", "Status");
        List<List<String>> rows = rowsAll.stream().map(r -> List.of(
                safe(r.getEmployeeCode()),
                safe(r.getEmployeeName()),
                safe(r.getDepartmentName()),
                safe(r.getDesignationName()),
                r.getEligibleDays() + "/" + r.getTotalPeriodDays(),
                fmt(r.getTotalEarnings()),
                fmt(r.getTotalDeductions()),
                fmt(r.getEmployerContributions()),
                fmt(r.getActualTdsDeducted()),
                fmt(r.getNetPayable()),
                String.valueOf(r.getCalculationStatus())
        )).toList();
        return render(format, org, "Payroll Register", "Run ID: " + runId, headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportDepartmentSummary(UUID orgId, UUID runId, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        List<PayrollGroupSummaryRow> items = reportService.getDepartmentSummary(orgId, runId);
        List<String> headers = List.of("Dept Code", "Department", "Employees", "Earnings", "Deductions", "Employer Contrib.", "Net Payable");
        List<List<String>> rows = items.stream().map(d -> List.of(
                safe(d.getGroupCode()), safe(d.getGroupName()), String.valueOf(d.getEmployeeCount()),
                fmt(d.getTotalEarnings()), fmt(d.getTotalDeductions()),
                fmt(d.getTotalEmployerContributions()), fmt(d.getTotalNetPayable())
        )).toList();
        return render(format, org, "Department Payroll Summary", "Run ID: " + runId, headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportReconciliation(UUID orgId, UUID runId, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        PayrollReconciliationResponse rec = reconciliationService.getReconciliation(orgId, runId);
        List<String> headers = List.of("Code", "Employee", "Net Payable", "Effective Paid", "Reversed", "Outstanding");
        List<List<String>> rows = rec.getEmployees().stream().map(e -> List.of(
                safe(e.getEmployeeCode()), safe(e.getEmployeeName()),
                fmt(e.getNetPayable()), fmt(e.getEffectivePaid()),
                fmt(e.getReversedPayments()), fmt(e.getOutstandingPayable())
        )).toList();
        return render(format, org, "Payroll Accounting Reconciliation",
                safe(rec.getPeriodName()) + " Run #" + rec.getRunNumber() + " | Diff: " + fmt(rec.getReconciliationDifference()),
                headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportDisbursements(UUID orgId, UUID runId, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        List<PayrollPaymentAllocationResponse> items = disbursementService.listRunAllocations(orgId, runId);
        List<String> headers = List.of("Date", "Code", "Employee", "Voucher #", "Account", "Amount", "Reference", "Status");
        List<List<String>> rows = items.stream().map(a -> List.of(
                String.valueOf(a.getPaymentDate()), safe(a.getEmployeeCode()), safe(a.getEmployeeName()),
                safe(a.getPaymentVoucherNumber()), safe(a.getPaymentAccountCode()),
                fmt(a.getPaymentAmount()), safe(a.getPaymentReference()), String.valueOf(a.getStatus())
        )).toList();
        return render(format, org, "Salary Disbursement Report", "Run ID: " + runId, headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportTdsReport(UUID orgId, String financialYear, UUID runId, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        List<PayrollTdsReportRow> items = reportService.getTdsReport(orgId, financialYear, runId);
        List<String> headers = List.of("Code", "Employee", "Regime", "Projected Gross", "Taxable Income", "Annual Est. Tax", "Prior TDS", "Suggested Monthly TDS", "Actual Run TDS");
        List<List<String>> rows = items.stream().map(t -> List.of(
                safe(t.getEmployeeCode()), safe(t.getEmployeeName()),
                t.getRegime() != null ? t.getRegime().name() : "—",
                fmt(t.getProjectedAnnualGross()), fmt(t.getTaxableIncome()), fmt(t.getAnnualEstimatedTax()),
                fmt(t.getTdsAlreadyDeducted()), fmt(t.getSuggestedMonthlyTds()), fmt(t.getActualRunTdsDeducted())
        )).toList();
        return render(format, org, "TDS Deduction & Tax Calculation Summary", "FY: " + financialYear, headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportJoiningsExits(UUID orgId, LocalDate fromDate, LocalDate toDate, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        List<EmployeeJoiningExitRow> items = reportService.getJoiningsExits(orgId, fromDate, toDate);
        List<String> headers = List.of("Code", "Employee", "Department", "Designation", "Joining Date", "Exit Date", "Status", "Type");
        List<List<String>> rows = items.stream().map(e -> List.of(
                safe(e.getEmployeeCode()), safe(e.getEmployeeName()),
                safe(e.getDepartmentName()), safe(e.getDesignationName()),
                e.getJoiningDate() != null ? e.getJoiningDate().toString() : "—",
                e.getExitDate() != null ? e.getExitDate().toString() : "—",
                String.valueOf(e.getEmploymentStatus()), String.valueOf(e.getEmploymentType())
        )).toList();
        return render(format, org, "Employee Joining & Exit Report", "Generated Report", headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportSalaryStatementPdf(UUID orgId, UUID runId, UUID employeeId) {
        EmployeeSalaryStatementResponse stmt = reportService.getSalaryStatement(orgId, runId, employeeId);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, new Color(255, 102, 0));
            Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.DARK_GRAY);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);

            doc.add(new Paragraph(safe(stmt.getOrganizationName()) + " — Employee Salary Statement", titleFont));
            if (stmt.getOrganizationGstin() != null && !stmt.getOrganizationGstin().isBlank()) {
                doc.add(new Paragraph("GSTIN: " + stmt.getOrganizationGstin(), bodyFont));
            }
            doc.add(new Paragraph("Period: " + stmt.getPeriodName() + " (" + stmt.getPeriodStart() + " to " + stmt.getPeriodEnd() + ") | Status: FINALIZED", bodyFont));
            doc.add(new Paragraph("Employee: " + stmt.getEmployeeCode() + " - " + stmt.getEmployeeName()
                    + " | Dept: " + safe(stmt.getDepartmentName()) + " | Desig: " + safe(stmt.getDesignationName()), bodyFont));
            doc.add(new Paragraph("Payable Days: " + stmt.getEligibleDays() + " / " + stmt.getTotalPeriodDays()
                    + " | Generated: " + stmt.getGeneratedAt(), bodyFont));
            doc.add(new Paragraph(" ", bodyFont));

            PdfPTable table = new PdfPTable(3);
            table.setWidthPercentage(100);
            addCell(table, "Component", headFont, true);
            addCell(table, "Category", headFont, true);
            addCell(table, "Amount (INR)", headFont, true);

            for (PayrollRunItemLineResponse l : stmt.getEarningsLines()) {
                addCell(table, l.getComponentCode() + " - " + l.getComponentName(), bodyFont, false);
                addCell(table, "EARNING", bodyFont, false);
                addCell(table, fmt(l.getCalculatedAmount()), bodyFont, false);
            }
            for (PayrollRunItemLineResponse l : stmt.getDeductionLines()) {
                addCell(table, l.getComponentCode() + " - " + l.getComponentName(), bodyFont, false);
                addCell(table, "DEDUCTION", bodyFont, false);
                addCell(table, fmt(l.getCalculatedAmount()), bodyFont, false);
            }
            for (PayrollRunItemLineResponse l : stmt.getEmployerContributionLines()) {
                addCell(table, l.getComponentCode() + " - " + l.getComponentName(), bodyFont, false);
                addCell(table, "EMPLOYER CONTRIBUTION", bodyFont, false);
                addCell(table, fmt(l.getCalculatedAmount()), bodyFont, false);
            }
            doc.add(table);
            doc.add(new Paragraph(" ", bodyFont));
            doc.add(new Paragraph("Gross Earnings: INR " + fmt(stmt.getGrossEarnings())
                    + " | Total Deductions: INR " + fmt(stmt.getTotalDeductions())
                    + " (TDS Deducted: INR " + fmt(stmt.getTdsDeducted()) + ")"
                    + " | Net Salary: INR " + fmt(stmt.getNetSalary()), headFont));

            doc.close();
            return baos.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate salary statement PDF", ex);
        }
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
        sb.append(String.join(",", headers.stream().map(this::csvEscape).toList())).append('\n');
        for (List<String> row : rows) {
            sb.append(String.join(",", row.stream().map(this::csvEscape).toList())).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private byte[] renderXlsx(String title, List<String> headers, List<List<String>> rows) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(sanitizeSheetName(title));
            Row hdr = sheet.createRow(0);
            for (int i = 0; i < headers.size(); i++) {
                hdr.createCell(i).setCellValue(sanitizeFormula(headers.get(i)));
            }
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r + 1);
                List<String> vals = rows.get(r);
                for (int c = 0; c < vals.size(); c++) {
                    row.createCell(c).setCellValue(sanitizeFormula(vals.get(c)));
                }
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
            for (List<String> row : rows) {
                for (String val : row) addCell(table, val, bodyFont, false);
            }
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
        String s = sanitizeFormula(value);
        return "\"" + s.replace("\"", "\"\"") + "\"";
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

    private String sanitizeSheetName(String name) {
        return name.replaceAll("[\\\\/?*\\[\\]:]", "_").substring(0, Math.min(name.length(), 30));
    }

    private String fmt(BigDecimal val) {
        return val != null ? val.setScale(2, RoundingMode.HALF_UP).toPlainString() : "0.00";
    }

    private String safe(String val) {
        return val != null ? val : "—";
    }
}
