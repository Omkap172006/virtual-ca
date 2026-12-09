package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.banking.BankCsvColumnMapping;
import com.virtualca.dto.accounting.banking.BankStatementImportResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.BankAccount;
import com.virtualca.model.accounting.BankImportStatus;
import com.virtualca.model.accounting.BankTransactionDirection;
import com.virtualca.repository.accounting.BankAccountRepository;
import com.virtualca.repository.accounting.BankStatementImportRepository;
import com.virtualca.repository.accounting.BankStatementTransactionRepository;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BankStatementCsvParserAndServiceTest {

    @Mock private BankAccountRepository bankAccountRepository;
    @Mock private BankStatementImportRepository importRepository;
    @Mock private BankStatementTransactionRepository transactionRepository;
    @Mock private AuditLogService auditLogService;

    private BankStatementCsvParser parser;
    private BankStatementService service;
    private UUID orgId;
    private UUID bankId;
    private BankAccount bank;

    @BeforeEach
    void setUp() {
        parser = new BankStatementCsvParser();
        service = new BankStatementService(bankAccountRepository, importRepository, transactionRepository, parser, auditLogService);
        orgId = UUID.randomUUID();
        bankId = UUID.randomUUID();
        bank = new BankAccount();
        bank.setId(bankId);
        bank.setOrganizationId(orgId);
        bank.setBankName("HDFC Bank");
        bank.setAccountNumberMasked("XXXXXX1234");
        bank.setActive(true);
    }

    @Test
    void parser_parsesDatesAmountsCustomMappingAndRejectsInvalidRows() {
        String csv = """
                TxnDate,Narration,Withdrawal,Deposit,UTR,Bal
                15/06/2026,"NEFT Inward, Client A",,"₹1,500.50",UTR001,5500.50
                16-06-2026,Bank Charges,25.00,,UTR002,5475.50
                17/06/2026,Both Populated,10.00,20.00,UTR003,
                18/06/2026,Neither Populated,,,UTR004,
                bad-date,Bad Date,10.00,,UTR005,
                """;
        BankCsvColumnMapping map = new BankCsvColumnMapping();
        map.setDateColumn("TxnDate");
        map.setDescriptionColumn("Narration");
        map.setDebitColumn("Withdrawal");
        map.setCreditColumn("Deposit");
        map.setReferenceColumn("UTR");
        map.setBalanceColumn("Bal");

        byte[] bytes = csv.getBytes(StandardCharsets.UTF_8);
        BankStatementCsvParser.ParsedStatement parsed = parser.parse(new ByteArrayInputStream(bytes), bytes.length, map);

        assertEquals(5, parsed.rows().size());
        assertTrue(parsed.rows().get(0).valid());
        assertEquals(BankTransactionDirection.CREDIT, parsed.rows().get(0).direction());
        assertEquals(0, new BigDecimal("1500.50").compareTo(parsed.rows().get(0).amount()));
        assertTrue(parsed.rows().get(1).valid());
        assertEquals(BankTransactionDirection.DEBIT, parsed.rows().get(1).direction());
        assertFalse(parsed.rows().get(2).valid());
        assertFalse(parsed.rows().get(3).valid());
        assertFalse(parsed.rows().get(4).valid());
    }

    @Test
    void parser_supportsSignedAmountAndRejectsEmptyMissingColsAndLimits() {
        String signedCsv = """
                Date,Description,Amount,Reference
                2026-06-01,Deposit,500.00,R1
                2026-06-02,Fee,(50.00),R2
                """;
        BankCsvColumnMapping map = new BankCsvColumnMapping();
        map.setUseSignedAmount(true);
        map.setSignedAmountColumn("Amount");

        byte[] bytes = signedCsv.getBytes(StandardCharsets.UTF_8);
        BankStatementCsvParser.ParsedStatement parsed = parser.parse(new ByteArrayInputStream(bytes), bytes.length, map);
        assertEquals(BankTransactionDirection.CREDIT, parsed.rows().get(0).direction());
        assertEquals(BankTransactionDirection.DEBIT, parsed.rows().get(1).direction());
        assertEquals(0, new BigDecimal("50.00").compareTo(parsed.rows().get(1).amount()));

        assertThrows(IllegalArgumentException.class, () -> parser.parse(new ByteArrayInputStream(new byte[0]), 0, null));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(
                new ByteArrayInputStream("A,B\n1,2\n".getBytes(StandardCharsets.UTF_8)), 7, null));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(
                new ByteArrayInputStream("Date,Description,Debit,Credit\n".getBytes(StandardCharsets.UTF_8)),
                BankStatementCsvParser.MAX_FILE_SIZE_BYTES + 1, null));

        StringBuilder tooMany = new StringBuilder("Date,Description,Debit,Credit\n");
        for (int i = 0; i < BankStatementCsvParser.MAX_ROWS + 1; i++) {
            tooMany.append("2026-06-01,Row,").append(i + 1).append(",\n");
        }
        byte[] manyBytes = tooMany.toString().getBytes(StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class, () -> parser.parse(new ByteArrayInputStream(manyBytes), manyBytes.length, null));
    }

    @Test
    void preview_detectsIntraFileAndPriorDuplicatesWhilePreservingDistinctReferences() {
        when(bankAccountRepository.findByIdAndOrganizationId(bankId, orgId)).thenReturn(Optional.of(bank));

        String csv = """
                Date,Description,Debit,Credit,Reference
                2026-06-01,UPI Payment,100.00,,REF-1
                2026-06-01,UPI Payment,100.00,,REF-1
                2026-06-01,UPI Payment,100.00,,REF-2
                2026-06-02,Prior Tx,,250.00,REF-PRIOR
                """;
        String priorHash = BankStatementCsvParser.computeFingerprint(
                orgId, bankId, java.time.LocalDate.of(2026, 6, 2), BankTransactionDirection.CREDIT,
                new BigDecimal("250.00"), "REF-PRIOR", "Prior Tx", null, null);
        when(transactionRepository.findExistingHashes(eq(orgId), eq(bankId), any()))
                .thenReturn(Set.of(priorHash));

        MockMultipartFile file = new MockMultipartFile("file", "stmt.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        BankStatementImportResponse res = service.previewImport(orgId, bankId, file, null);

        assertEquals(BankImportStatus.PREVIEWED, res.status());
        assertEquals(4, res.totalRows());
        assertEquals(2, res.acceptedRows());
        assertEquals(2, res.duplicateRows());
        assertEquals(0, res.rejectedRows());
        assertEquals("VALID", res.rows().get(0).rowStatus());
        assertEquals("DUPLICATE", res.rows().get(1).rowStatus());
        assertEquals("VALID", res.rows().get(2).rowStatus());
        assertEquals("DUPLICATE", res.rows().get(3).rowStatus());
        verify(transactionRepository, never()).saveAll(any());
    }

    @Test
    void preview_rejectsCrossOrgBankAccount() {
        when(bankAccountRepository.findByIdAndOrganizationId(bankId, orgId)).thenReturn(Optional.empty());
        MockMultipartFile file = new MockMultipartFile("file", "stmt.csv", "text/csv", "Date,Description,Debit,Credit\n2026-06-01,X,10,\n".getBytes(StandardCharsets.UTF_8));
        assertThrows(ResourceNotFoundException.class, () -> service.previewImport(orgId, bankId, file, null));
    }
}
