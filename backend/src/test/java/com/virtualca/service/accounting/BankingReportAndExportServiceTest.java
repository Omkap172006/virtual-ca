package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.banking.*;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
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
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BankingReportAndExportServiceTest {

    @Mock private BankAccountRepository bankAccountRepository;
    @Mock private ChartOfAccountRepository chartOfAccountRepository;
    @Mock private JournalEntryLineRepository journalEntryLineRepository;
    @Mock private BankStatementTransactionRepository transactionRepository;
    @Mock private BankReconciliationRepository reconciliationRepository;
    @Mock private BankReconciliationService reconciliationService;
    @Mock private BankAdjustmentRepository adjustmentRepository;
    @Mock private AccountingVoucherRepository voucherRepository;
    @Mock private BankStatementService statementService;
    @Mock private OrganizationRepository organizationRepository;

    private BankingReportService reportService;
    private BankingExportService exportService;

    private final UUID orgId = UUID.randomUUID();
    private final UUID bankAccountId = UUID.randomUUID();
    private final UUID ledgerId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        reportService = new BankingReportService(
                bankAccountRepository,
                chartOfAccountRepository,
                journalEntryLineRepository,
                transactionRepository,
                reconciliationRepository,
                reconciliationService,
                adjustmentRepository,
                voucherRepository,
                statementService);
        exportService = new BankingExportService(reportService, organizationRepository);
    }

    @Test
    void getBankAccountActivity_computesOpeningDebitsCreditsClosingAndStatementTotals() {
        LocalDate from = LocalDate.of(2026, 4, 1);
        LocalDate to = LocalDate.of(2026, 4, 30);

        BankAccount ba = new BankAccount();
        ba.setId(bankAccountId);
        ba.setOrganizationId(orgId);
        ba.setLedgerAccountId(ledgerId);
        ba.setBankName("HDFC Bank");
        ba.setAccountNumberMasked("XXXXXX1234");

        ChartOfAccount coa = new ChartOfAccount();
        coa.setId(ledgerId);
        coa.setOrganizationId(orgId);
        coa.setAccountCode("1020");
        coa.setAccountName("HDFC Current");
        coa.setOpeningBalance(new BigDecimal("1000.0000"));

        when(bankAccountRepository.findByIdAndOrganizationId(bankAccountId, orgId)).thenReturn(Optional.of(ba));
        when(chartOfAccountRepository.findById(ledgerId)).thenReturn(Optional.of(coa));
        when(journalEntryLineRepository.sumPostedNetBalanceForAccountUpTo(orgId, ledgerId, from.minusDays(1)))
                .thenReturn(new BigDecimal("500.0000"));
        when(journalEntryLineRepository.summarizePostedDebitsAndCreditsBetween(orgId, ledgerId, from, to))
                .thenReturn(List.<Object[]>of(new Object[]{new BigDecimal("800.0000"), new BigDecimal("200.0000")}));
        when(transactionRepository.summarizeActivityBetween(orgId, bankAccountId, from, to))
                .thenReturn(List.<Object[]>of(new Object[]{3L, new BigDecimal("800.0000"), new BigDecimal("250.0000"), new BigDecimal("800.0000")}));

        BankAccountActivityReportResponse act = reportService.getBankAccountActivity(orgId, bankAccountId, from, to);
        assertEquals(new BigDecimal("1500.0000"), act.getOpeningBookBalance());
        assertEquals(new BigDecimal("800.0000"), act.getBookDebits());
        assertEquals(new BigDecimal("200.0000"), act.getBookCredits());
        assertEquals(new BigDecimal("2100.0000"), act.getClosingBookBalance());
        assertEquals(3L, act.getStatementTransactionCount());
        assertEquals(new BigDecimal("800.0000"), act.getMatchedStatementAmount());
        assertEquals(new BigDecimal("250.0000"), act.getUnmatchedStatementAmount());

        assertThrows(IllegalArgumentException.class, () ->
                reportService.getBankAccountActivity(orgId, bankAccountId, to, from));
    }

    @Test
    void exports_csvXlsxPdfAndEscapesFormulaInjection() throws Exception {
        Organization org = new Organization();
        org.setId(orgId);
        org.setBusinessName("Acme Pvt Ltd");
        when(organizationRepository.findById(orgId)).thenReturn(Optional.of(org));

        BankStatementTransactionResponse tx = new BankStatementTransactionResponse(
                UUID.randomUUID(), orgId, bankAccountId, "HDFC Bank", "XXXXXX1234", UUID.randomUUID(), 1,
                LocalDate.of(2026, 4, 15), null, "=CMD() Fee", "+REF1",
                BankTransactionDirection.DEBIT, new BigDecimal("50.0000"), null,
                BigDecimal.ZERO, BankTransactionStatus.UNMATCHED, null);

        when(statementService.listTransactions(eq(orgId), eq(bankAccountId), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), eq(0), eq(100)))
                .thenReturn(new PaginatedResponse<>(List.of(tx), 0, 100, 1, 1, true));

        byte[] csv = exportService.exportTransactionRegister(orgId, bankAccountId, null, null, null, null, null, null, ExportFormat.CSV);
        String csvStr = new String(csv, StandardCharsets.UTF_8);
        assertTrue(csvStr.contains("'=CMD() Fee"));
        assertTrue(csvStr.contains("'+REF1"));

        byte[] xlsx = exportService.exportTransactionRegister(orgId, bankAccountId, null, null, null, null, null, null, ExportFormat.XLSX);
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            assertEquals("'=CMD() Fee", wb.getSheetAt(0).getRow(4).getCell(3).getStringCellValue());
        }

        byte[] pdf = exportService.exportTransactionRegister(orgId, bankAccountId, null, null, null, null, null, null, ExportFormat.PDF);
        assertTrue(new String(pdf, 0, 4, StandardCharsets.US_ASCII).startsWith("%PDF"));
    }
}
