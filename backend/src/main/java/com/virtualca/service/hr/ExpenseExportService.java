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
import com.virtualca.model.hr.ExpenseAccountingStatus;
import com.virtualca.model.hr.ExpenseClaimStatus;
import com.virtualca.model.hr.ExpenseReimbursementStatus;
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
public class ExpenseExportService {

    public static final int MAX_EXPORT_ROWS = 10_000;
    private static final int BATCH_SIZE = 100;

    private final ExpenseReportService reportService;
    private final ExpenseReimbursementService reimbursementService;
    private final OrganizationRepository organizationRepository;

    public ExpenseExportService(ExpenseReportService reportService,
                                ExpenseReimbursementService reimbursementService,
                                OrganizationRepository organizationRepository) {
        this.reportService = reportService;
        this.reimbursementService = reimbursementService;
        this.organizationRepository = organizationRepository;
    }

    @Transactional(readOnly = true)
    public byte[] exportSummary(UUID orgId, UUID fyId, LocalDate fromDate, LocalDate toDate,
                                UUID employeeId, UUID departmentId, UUID categoryId,
                                ExpenseClaimStatus status, ExpenseAccountingStatus accrualStatus,
                                ExpenseReimbursementStatus reimbursementStatus, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        ExpenseSummaryReportResponse s = reportService.getSummaryReport(
                orgId, fyId, fromDate, toDate, employeeId, departmentId, categoryId, status, accrualStatus, reimbursementStatus);
        List<String> headers = List.of("Metric", "Count", "Amount");
        List<List<String>> rows = List.of(
                List.of("Submitted Claims", String.valueOf(s.getTotalClaimsSubmitted()), fmt(s.getTotalSubmittedAmount())),
                List.of("Approved Claims", String.valueOf(s.getTotalClaimsApproved()), fmt(s.getTotalApprovedAmount())),
                List.of("Rejected Claims", String.valueOf(s.getTotalClaimsRejected()), "0.00"),
                List.of("Accrued Claims", String.valueOf(s.getTotalClaimsAccrued()), fmt(s.getTotalAccruedAmount())),
                List.of("Partially Paid Claims", String.valueOf(s.getTotalClaimsPartiallyPaid()), "-"),
                List.of("Paid Claims", String.valueOf(s.getTotalClaimsPaid()), fmt(s.getTotalPaidAmount())),
                List.of("Outstanding Payable", "-", fmt(s.getTotalOutstandingPayable())),
                List.of("Reversed Accruals", String.valueOf(s.getTotalReversedAccrualsCount()), fmt(s.getTotalReversedAccrualsAmount())),
                List.of("Reversed Payments", String.valueOf(s.getTotalReversedPaymentsCount()), fmt(s.getTotalReversedPaymentsAmount()))
        );
        return render(format, org, "Expense Summary Report", dateSubtitle(fromDate, toDate), headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportClaimRegister(UUID orgId, UUID fyId, LocalDate fromDate, LocalDate toDate,
                                      UUID employeeId, UUID departmentId, UUID categoryId,
                                      ExpenseClaimStatus status, ExpenseAccountingStatus accrualStatus,
                                      ExpenseReimbursementStatus reimbursementStatus, String search,
                                      String sortBy, String sortDir, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        List<ExpenseClaimRegisterRow> all = new ArrayList<>();
        int page = 0;
        while (all.size() < MAX_EXPORT_ROWS) {
            PaginatedResponse<ExpenseClaimRegisterRow> p = reportService.getClaimRegister(
                    orgId, fyId, fromDate, toDate, employeeId, departmentId, categoryId,
                    status, accrualStatus, reimbursementStatus, search, sortBy, sortDir, page++, BATCH_SIZE);
            all.addAll(p.getContent());
            if (p.isLast() || p.getContent().isEmpty()) break;
        }
        List<String> headers = List.of("Claim #", "Employee Code", "Employee", "Department", "Date", "Total", "Status", "Accrual", "Journal #", "Paid", "Outstanding");
        List<List<String>> rows = all.stream().map(r -> List.of(
                safe(r.getClaimNumber()),
                safe(r.getEmployeeCode()),
                safe(r.getEmployeeName()),
                safe(r.getDepartmentName()),
                String.valueOf(r.getClaimDate()),
                fmt(r.getTotalAmount()),
                String.valueOf(r.getStatus()),
                r.getAccountingStatus() != null ? String.valueOf(r.getAccountingStatus()) : "NONE",
                safe(r.getJournalEntryNumber()),
                fmt(r.getPaidAmount()),
                fmt(r.getOutstandingAmount())
        )).toList();
        return render(format, org, "Expense Claim Register", dateSubtitle(fromDate, toDate), headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportCategoryReport(UUID orgId, UUID fyId, LocalDate fromDate, LocalDate toDate,
                                       UUID employeeId, UUID departmentId, UUID categoryId,
                                       ExpenseClaimStatus status, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        List<ExpenseGroupReportRow> items = reportService.getCategoryReport(
                orgId, fyId, fromDate, toDate, employeeId, departmentId, categoryId, status);
        List<String> headers = List.of("Category Code", "Category Name", "Claims", "Submitted", "Approved", "Accrued", "Paid", "Outstanding");
        List<List<String>> rows = items.stream().map(r -> List.of(
                safe(r.getGroupCode()), safe(r.getGroupName()), String.valueOf(r.getClaimCount()),
                fmt(r.getSubmittedAmount()), fmt(r.getApprovedAmount()), fmt(r.getAccruedAmount()),
                fmt(r.getPaidAmount()), fmt(r.getOutstandingAmount())
        )).toList();
        return render(format, org, "Category-Wise Expense Report", dateSubtitle(fromDate, toDate), headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportEmployeeReport(UUID orgId, UUID fyId, LocalDate fromDate, LocalDate toDate,
                                       UUID employeeId, UUID departmentId, UUID categoryId,
                                       ExpenseClaimStatus status, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        List<ExpenseGroupReportRow> items = reportService.getEmployeeReport(
                orgId, fyId, fromDate, toDate, employeeId, departmentId, categoryId, status);
        List<String> headers = List.of("Employee Code", "Employee Name", "Department", "Claims", "Approved", "Accrued", "Reimbursed", "Outstanding");
        List<List<String>> rows = items.stream().map(r -> List.of(
                safe(r.getGroupCode()), safe(r.getGroupName()), safe(r.getSecondaryLabel()),
                String.valueOf(r.getClaimCount()), fmt(r.getApprovedAmount()), fmt(r.getAccruedAmount()),
                fmt(r.getPaidAmount()), fmt(r.getOutstandingAmount())
        )).toList();
        return render(format, org, "Employee-Wise Expense Report", dateSubtitle(fromDate, toDate), headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportDepartmentReport(UUID orgId, UUID fyId, LocalDate fromDate, LocalDate toDate,
                                         UUID departmentId, UUID categoryId,
                                         ExpenseClaimStatus status, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        List<ExpenseGroupReportRow> items = reportService.getDepartmentReport(
                orgId, fyId, fromDate, toDate, departmentId, categoryId, status);
        List<String> headers = List.of("Dept Code", "Department", "Employees", "Claims", "Approved", "Accrued", "Reimbursed", "Outstanding");
        List<List<String>> rows = items.stream().map(r -> List.of(
                safe(r.getGroupCode()), safe(r.getGroupName()), String.valueOf(r.getEmployeeCount()),
                String.valueOf(r.getClaimCount()), fmt(r.getApprovedAmount()), fmt(r.getAccruedAmount()),
                fmt(r.getPaidAmount()), fmt(r.getOutstandingAmount())
        )).toList();
        return render(format, org, "Department-Wise Expense Report", dateSubtitle(fromDate, toDate), headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportAgingReport(UUID orgId, LocalDate asOfDate, UUID employeeId, UUID departmentId,
                                    UUID categoryId, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        ExpenseAgingReportResponse aging = reportService.getAgingReport(orgId, asOfDate, employeeId, departmentId, categoryId);
        List<String> headers = List.of("Bucket / Claim #", "Count / Employee", "Outstanding Payable");
        List<List<String>> rows = new ArrayList<>();
        for (ExpenseAgingBucketRow b : aging.getBuckets()) {
            rows.add(List.of(b.getBucketLabel(), String.valueOf(b.getClaimCount()), fmt(b.getOutstandingAmount())));
        }
        rows.add(List.of("TOTAL", "-", fmt(aging.getTotalOutstandingPayable())));
        return render(format, org, "Expense Reimbursement Aging", "As of " + aging.getAsOfDate() + " (Basis: " + aging.getAgingBasis() + ")", headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportReconciliation(UUID orgId, UUID fyId, LocalDate fromDate, LocalDate toDate, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        ExpenseAccountingReconciliationResponse rec = reportService.getAccountingReconciliation(orgId, fyId, fromDate, toDate);
        List<String> headers = List.of("Reconciliation Item", "Count", "Amount");
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of("Approved Awaiting Accrual", String.valueOf(rec.getApprovedAwaitingAccrualCount()), fmt(rec.getApprovedAwaitingAccrualAmount())));
        rows.add(List.of("Posted Expense Accruals", String.valueOf(rec.getPostedAccrualsCount()), fmt(rec.getPostedAccrualsAmount())));
        rows.add(List.of("Reversed Expense Accruals", String.valueOf(rec.getReversedAccrualsCount()), fmt(rec.getReversedAccrualsAmount())));
        rows.add(List.of("Effective Posted Allocations", String.valueOf(rec.getPostedAllocationsCount()), fmt(rec.getPostedAllocationsAmount())));
        rows.add(List.of("Reversed Payment Allocations", String.valueOf(rec.getReversedAllocationsCount()), fmt(rec.getReversedAllocationsAmount())));
        rows.add(List.of("Net Outstanding Payable", "-", fmt(rec.getOutstandingPayable())));
        rows.add(List.of("Detected Mismatches", String.valueOf(rec.getMismatches().size()), "-"));
        for (ExpenseReconciliationMismatchRow m : rec.getMismatches()) {
            rows.add(List.of("MISMATCH: " + safe(m.getClaimNumber()), safe(m.getIssueType()), safe(m.getIssueDescription())));
        }
        return render(format, org, "Expense Accounting Reconciliation", dateSubtitle(fromDate, toDate), headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportPaymentHistory(UUID orgId, ExportFormat format) {
        Organization org = organizationRepository.findById(orgId).orElse(null);
        List<ExpenseReimbursementAllocationResponse> list = reimbursementService.listPayments(orgId);
        if (list.size() > MAX_EXPORT_ROWS) {
            list = list.subList(0, MAX_EXPORT_ROWS);
        }
        List<String> headers = List.of("Claim #", "Employee", "Voucher #", "Account", "Date", "Reference", "Amount", "Status");
        List<List<String>> rows = list.stream().map(p -> List.of(
                safe(p.getClaimNumber()),
                safe(p.getEmployeeName()),
                safe(p.getPaymentVoucherNumber()),
                safe(p.getPaymentAccountCode()),
                String.valueOf(p.getPaymentDate()),
                safe(p.getPaymentReference()),
                fmt(p.getPaymentAmount()),
                String.valueOf(p.getStatus())
        )).toList();
        return render(format, org, "Expense Reimbursement Payment History", "Generated " + LocalDate.now(), headers, rows);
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

    private String dateSubtitle(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null) return "Period: " + fromDate + " to " + toDate;
        if (fromDate != null) return "From: " + fromDate;
        if (toDate != null) return "Up to: " + toDate;
        return "All Dates (Generated " + LocalDate.now() + ")";
    }

    private String fmt(BigDecimal val) {
        return val != null ? val.setScale(2, RoundingMode.HALF_UP).toPlainString() : "0.00";
    }

    private String safe(String val) {
        return val != null ? val : "—";
    }
}
