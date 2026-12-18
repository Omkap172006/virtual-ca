package com.virtualca.service.hr;

import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.hr.PayrollAccrualPostRequest;
import com.virtualca.dto.hr.PayrollAccountingRecordResponse;
import com.virtualca.dto.hr.PayrollDisbursementRequest;
import com.virtualca.dto.hr.PayrollReconciliationResponse;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.hr.*;
import com.virtualca.repository.accounting.AccountingVoucherRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.JournalEntryRepository;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.AccountingPeriodService;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import com.virtualca.service.accounting.VoucherService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PayrollAccountingAndDisbursementUnitTest {

    @Mock private PayrollRunRepository runRepository;
    @Mock private PayrollPeriodRepository periodRepository;
    @Mock private PayrollRunItemRepository itemRepository;
    @Mock private PayrollRunItemLineRepository lineRepository;
    @Mock private PayrollAccountingRecordRepository accountingRecordRepository;
    @Mock private PayrollPaymentAllocationRepository allocationRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private ChartOfAccountRepository accountRepository;
    @Mock private JournalEntryRepository journalEntryRepository;
    @Mock private AccountingVoucherRepository voucherRepository;
    @Mock private DoubleEntryAccountingEngine doubleEntryEngine;
    @Mock private VoucherService voucherService;
    @Mock private AccountingPeriodService periodService;
    @Mock private AuditLogService auditLogService;

    private PayrollAccountingService accountingService;
    private PayrollDisbursementService disbursementService;
    private PayrollReconciliationService reconciliationService;

    private final UUID orgId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private final UUID periodId = UUID.randomUUID();
    private final UUID runId = UUID.randomUUID();
    private final UUID itemId = UUID.randomUUID();
    private final UUID empId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        accountingService = new PayrollAccountingService(
                runRepository, periodRepository, itemRepository, lineRepository,
                accountingRecordRepository, allocationRepository, accountRepository,
                journalEntryRepository, doubleEntryEngine, periodService, auditLogService);
        disbursementService = new PayrollDisbursementService(
                runRepository, itemRepository, accountingRecordRepository, allocationRepository,
                employeeRepository, accountRepository, voucherRepository, voucherService, auditLogService);
        reconciliationService = new PayrollReconciliationService(
                runRepository, periodRepository, itemRepository, accountingRecordRepository,
                allocationRepository, journalEntryRepository);
    }

    private ChartOfAccount acct(UUID id, String code, AccountType type) {
        ChartOfAccount a = new ChartOfAccount();
        a.setId(id);
        a.setOrganizationId(orgId);
        a.setAccountCode(code);
        a.setAccountName(code + " Name");
        a.setAccountType(type);
        a.setActive(true);
        return a;
    }

    private PayrollRun finalizedRun(BigDecimal netTotal) {
        PayrollRun r = new PayrollRun();
        r.setId(runId);
        r.setOrganizationId(orgId);
        r.setPayrollPeriodId(periodId);
        r.setRunNumber(1);
        r.setStatus(PayrollRunStatus.FINALIZED);
        r.setTotalNetPayable(netTotal);
        return r;
    }

    private PayrollRunItem calculatedItem(BigDecimal net) {
        PayrollRunItem item = new PayrollRunItem();
        item.setId(itemId);
        item.setOrganizationId(orgId);
        item.setPayrollRunId(runId);
        item.setEmployeeId(empId);
        item.setEmployeeCodeSnapshot("EMP-001");
        item.setEmployeeNameSnapshot("Aarav");
        item.setCalculationStatus(PayrollItemCalculationStatus.CALCULATED);
        item.setNetPayable(net);
        return item;
    }

    private PayrollRunItemLine line(SalaryComponentCategory cat, String code, BigDecimal amt, UUID glId) {
        PayrollRunItemLine l = new PayrollRunItemLine();
        l.setId(UUID.randomUUID());
        l.setOrganizationId(orgId);
        l.setPayrollRunItemId(itemId);
        l.setCategory(cat);
        l.setComponentCode(code);
        l.setCalculatedAmount(amt);
        l.setGlAccountId(glId);
        return l;
    }

    @Test
    void postAccrual_balancesMultiAccountEarningsDeductionsAndEmployerContributions() {
        UUID salExp1 = UUID.randomUUID();
        UUID salExp2 = UUID.randomUUID();
        UUID ptPayable = UUID.randomUUID();
        UUID empPfExp = UUID.randomUUID();
        UUID empPfPay = UUID.randomUUID();
        UUID netPayableAcct = UUID.randomUUID();
        UUID jeId = UUID.randomUUID();

        PayrollPeriod period = new PayrollPeriod();
        period.setId(periodId);
        period.setOrganizationId(orgId);
        period.setPeriodName("April 2026");
        period.setPayrollYear(2026);
        period.setPayrollMonth(4);

        when(runRepository.findByIdAndOrganizationIdForUpdate(runId, orgId)).thenReturn(Optional.of(finalizedRun(new BigDecimal("69800.0000"))));
        when(accountingRecordRepository.findByOrganizationIdAndPayrollRunIdForUpdate(orgId, runId)).thenReturn(Optional.empty());
        when(periodRepository.findByIdAndOrganizationId(periodId, orgId)).thenReturn(Optional.of(period));
        when(itemRepository.findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(orgId, runId))
                .thenReturn(List.of(calculatedItem(new BigDecimal("69800.0000"))));
        when(lineRepository.findByOrganizationIdAndPayrollRunItemIdOrderBySegmentStartAscDisplayOrderAsc(orgId, itemId))
                .thenReturn(List.of(
                        line(SalaryComponentCategory.EARNING, "BASIC", new BigDecimal("50000.0000"), salExp1),
                        line(SalaryComponentCategory.EARNING, "HRA", new BigDecimal("20000.0000"), salExp2),
                        line(SalaryComponentCategory.DEDUCTION, "PT", new BigDecimal("200.0000"), ptPayable),
                        line(SalaryComponentCategory.EMPLOYER_CONTRIBUTION, "PF_ER", new BigDecimal("1800.0000"), empPfExp)
                ));

        when(accountRepository.findById(netPayableAcct)).thenReturn(Optional.of(acct(netPayableAcct, "2100", AccountType.LIABILITY)));
        when(accountRepository.findById(salExp1)).thenReturn(Optional.of(acct(salExp1, "5100", AccountType.EXPENSE)));
        when(accountRepository.findById(salExp2)).thenReturn(Optional.of(acct(salExp2, "5101", AccountType.EXPENSE)));
        when(accountRepository.findById(ptPayable)).thenReturn(Optional.of(acct(ptPayable, "2200", AccountType.LIABILITY)));
        when(accountRepository.findById(empPfExp)).thenReturn(Optional.of(acct(empPfExp, "5200", AccountType.EXPENSE)));
        when(accountRepository.findById(empPfPay)).thenReturn(Optional.of(acct(empPfPay, "2300", AccountType.LIABILITY)));

        JournalEntryResponse jeResp = new JournalEntryResponse();
        jeResp.setId(jeId);
        jeResp.setEntryNumber("JE-2026-0001");
        when(doubleEntryEngine.createJournalEntry(eq(orgId), any(JournalEntryRequest.class), eq(actorId), eq("owner@test.in")))
                .thenReturn(jeResp);
        when(accountingRecordRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PayrollAccrualPostRequest req = new PayrollAccrualPostRequest();
        req.setPostingDate(LocalDate.of(2026, 4, 30));
        req.setNetSalaryPayableAccountId(netPayableAcct);
        req.setEmployerContributionPayableAccountId(empPfPay);

        PayrollAccountingRecordResponse resp = accountingService.postAccrual(orgId, runId, req, actorId, "owner@test.in");

        assertEquals(new BigDecimal("70000.0000"), resp.getTotalSalaryExpense());
        assertEquals(new BigDecimal("1800.0000"), resp.getTotalEmployerContribExpense());
        assertEquals(new BigDecimal("69800.0000"), resp.getTotalNetSalaryPayable());
        assertEquals(new BigDecimal("200.0000"), resp.getTotalEmployeeDeductionLiability());
        assertEquals(new BigDecimal("1800.0000"), resp.getTotalEmployerContribPayable());
        assertEquals(new BigDecimal("71800.0000"), resp.getTotalDebit());
        assertEquals(new BigDecimal("71800.0000"), resp.getTotalCredit());

        ArgumentCaptor<JournalEntryRequest> jeCap = ArgumentCaptor.forClass(JournalEntryRequest.class);
        verify(doubleEntryEngine).createJournalEntry(eq(orgId), jeCap.capture(), eq(actorId), eq("owner@test.in"));
        assertTrue(jeCap.getValue().isAutoPost());
        assertEquals(6, jeCap.getValue().getLines().size());
    }

    @Test
    void postAccrual_rejectsMissingGlMappingAndInvalidCategoryAndDuplicateAccrual() {
        UUID netPayableAcct = UUID.randomUUID();
        when(runRepository.findByIdAndOrganizationIdForUpdate(runId, orgId)).thenReturn(Optional.of(finalizedRun(new BigDecimal("50000.0000"))));
        when(accountRepository.findById(netPayableAcct)).thenReturn(Optional.of(acct(netPayableAcct, "2100", AccountType.LIABILITY)));
        when(itemRepository.findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(orgId, runId))
                .thenReturn(List.of(calculatedItem(new BigDecimal("50000.0000"))));
        when(lineRepository.findByOrganizationIdAndPayrollRunItemIdOrderBySegmentStartAscDisplayOrderAsc(orgId, itemId))
                .thenReturn(List.of(line(SalaryComponentCategory.EARNING, "BASIC", new BigDecimal("50000.0000"), null)));

        PayrollAccrualPostRequest req = new PayrollAccrualPostRequest();
        req.setNetSalaryPayableAccountId(netPayableAcct);

        IllegalArgumentException missingEx = assertThrows(IllegalArgumentException.class,
                () -> accountingService.postAccrual(orgId, runId, req, actorId, "owner@test.in"));
        assertTrue(missingEx.getMessage().contains("Missing GL account mapping"));

        // Invalid category (ASSET instead of EXPENSE)
        UUID wrongAcct = UUID.randomUUID();
        when(accountRepository.findById(wrongAcct)).thenReturn(Optional.of(acct(wrongAcct, "1000", AccountType.ASSET)));
        when(lineRepository.findByOrganizationIdAndPayrollRunItemIdOrderBySegmentStartAscDisplayOrderAsc(orgId, itemId))
                .thenReturn(List.of(line(SalaryComponentCategory.EARNING, "BASIC", new BigDecimal("50000.0000"), wrongAcct)));

        IllegalArgumentException catEx = assertThrows(IllegalArgumentException.class,
                () -> accountingService.postAccrual(orgId, runId, req, actorId, "owner@test.in"));
        assertTrue(catEx.getMessage().contains("EXPENSE"));

        // Duplicate accrual
        when(accountingRecordRepository.findByOrganizationIdAndPayrollRunIdForUpdate(orgId, runId))
                .thenReturn(Optional.of(new PayrollAccountingRecord()));
        assertThrows(IllegalStateException.class,
                () -> accountingService.postAccrual(orgId, runId, req, actorId, "owner@test.in"));
    }

    @Test
    void disburseSalary_rejectsOverpayment_and_reverseAccrualBlockedAfterPayment() {
        UUID bankAcctId = UUID.randomUUID();
        PayrollAccountingRecord accrual = new PayrollAccountingRecord();
        accrual.setId(UUID.randomUUID());
        accrual.setOrganizationId(orgId);
        accrual.setPayrollRunId(runId);
        accrual.setPostingStatus(PayrollAccountingStatus.POSTED);
        accrual.setNetSalaryPayableAccountId(UUID.randomUUID());

        Employee emp = new Employee();
        emp.setId(empId);
        emp.setOrganizationId(orgId);
        emp.setEmployeeCode("EMP-001");

        when(runRepository.findByIdAndOrganizationIdForUpdate(runId, orgId)).thenReturn(Optional.of(finalizedRun(new BigDecimal("50000.0000"))));
        when(accountingRecordRepository.findByOrganizationIdAndPayrollRunIdForUpdate(orgId, runId)).thenReturn(Optional.of(accrual));
        when(itemRepository.findByIdAndOrganizationIdAndPayrollRunIdForUpdate(itemId, orgId, runId))
                .thenReturn(Optional.of(calculatedItem(new BigDecimal("50000.0000"))));
        when(employeeRepository.findByIdAndOrganizationId(empId, orgId)).thenReturn(Optional.of(emp));
        when(accountRepository.findById(bankAcctId)).thenReturn(Optional.of(acct(bankAcctId, "1010", AccountType.ASSET)));
        when(allocationRepository.sumEffectivePaidByItem(orgId, itemId)).thenReturn(new BigDecimal("30000.0000"));

        PayrollDisbursementRequest req = new PayrollDisbursementRequest();
        req.setPayrollRunId(runId);
        req.setPayrollRunItemId(itemId);
        req.setPaymentAccountId(bankAcctId);
        req.setPaymentAmount(new BigDecimal("25000.00"));
        req.setPaymentDate(LocalDate.of(2026, 5, 1));

        IllegalArgumentException overEx = assertThrows(IllegalArgumentException.class,
                () -> disbursementService.disburseSalary(orgId, req, actorId, "owner@test.in"));
        assertTrue(overEx.getMessage().contains("exceeds remaining payable balance"));

        when(allocationRepository.existsByOrganizationIdAndPayrollRunIdAndStatus(orgId, runId, PayrollPaymentStatus.POSTED))
                .thenReturn(true);
        IllegalStateException revEx = assertThrows(IllegalStateException.class,
                () -> accountingService.reverseAccrual(orgId, runId, "Correction", actorId, "owner@test.in"));
        assertTrue(revEx.getMessage().contains("active salary payments exist"));
    }

    @Test
    void reconciliation_excludesReversedPaymentsAndMatchesAccrual() {
        PayrollAccountingRecord accrual = new PayrollAccountingRecord();
        accrual.setOrganizationId(orgId);
        accrual.setPayrollRunId(runId);
        accrual.setJournalEntryId(UUID.randomUUID());
        accrual.setPostingStatus(PayrollAccountingStatus.POSTED);
        accrual.setTotalSalaryExpense(new BigDecimal("50000.0000"));
        accrual.setTotalNetSalaryPayable(new BigDecimal("50000.0000"));

        PayrollPaymentAllocation postedAlloc = new PayrollPaymentAllocation();
        postedAlloc.setPayrollRunItemId(itemId);
        postedAlloc.setPaymentAmount(new BigDecimal("20000.0000"));
        postedAlloc.setStatus(PayrollPaymentStatus.POSTED);

        PayrollPaymentAllocation reversedAlloc = new PayrollPaymentAllocation();
        reversedAlloc.setPayrollRunItemId(itemId);
        reversedAlloc.setPaymentAmount(new BigDecimal("10000.0000"));
        reversedAlloc.setStatus(PayrollPaymentStatus.REVERSED);

        when(runRepository.findByIdAndOrganizationId(runId, orgId)).thenReturn(Optional.of(finalizedRun(new BigDecimal("50000.0000"))));
        when(periodRepository.findByIdAndOrganizationId(periodId, orgId)).thenReturn(Optional.empty());
        when(accountingRecordRepository.findByOrganizationIdAndPayrollRunId(orgId, runId)).thenReturn(Optional.of(accrual));
        when(itemRepository.findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(orgId, runId))
                .thenReturn(List.of(calculatedItem(new BigDecimal("50000.0000"))));
        when(allocationRepository.findByOrganizationIdAndPayrollRunIdOrderByPaymentDateDescCreatedAtDesc(orgId, runId))
                .thenReturn(List.of(postedAlloc, reversedAlloc));
        when(journalEntryRepository.findById(accrual.getJournalEntryId())).thenReturn(Optional.empty());

        PayrollReconciliationResponse recon = reconciliationService.getReconciliation(orgId, runId);
        assertEquals(new BigDecimal("20000.0000"), recon.getTotalPayments());
        assertEquals(new BigDecimal("10000.0000"), recon.getReversedPayments());
        assertEquals(new BigDecimal("30000.0000"), recon.getOutstandingSalaryPayable());
        assertEquals(BigDecimal.ZERO.setScale(4), recon.getReconciliationDifference());
    }
}
