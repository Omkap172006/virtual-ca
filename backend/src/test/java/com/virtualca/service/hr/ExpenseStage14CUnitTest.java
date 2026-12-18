package com.virtualca.service.hr;

import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.accounting.VoucherRequest;
import com.virtualca.dto.accounting.VoucherResponse;
import com.virtualca.dto.hr.*;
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
class ExpenseStage14CUnitTest {

    @Mock private ExpenseClaimRepository claimRepository;
    @Mock private ExpenseClaimLineRepository lineRepository;
    @Mock private ExpenseCategoryRepository categoryRepository;
    @Mock private ExpenseAccountingRecordRepository accountingRecordRepository;
    @Mock private ExpenseReimbursementAllocationRepository allocationRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private ChartOfAccountRepository accountRepository;
    @Mock private JournalEntryRepository journalEntryRepository;
    @Mock private AccountingVoucherRepository voucherRepository;
    @Mock private DoubleEntryAccountingEngine doubleEntryEngine;
    @Mock private VoucherService voucherService;
    @Mock private AccountingPeriodService periodService;
    @Mock private AuditLogService auditLogService;

    private ExpenseClaimService claimService;
    private ExpenseAccountingService accountingService;
    private ExpenseReimbursementService reimbursementService;

    private final UUID orgId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private final UUID empUserId = UUID.randomUUID();
    private final UUID empId = UUID.randomUUID();
    private final UUID claimId = UUID.randomUUID();
    private final UUID expAcct1Id = UUID.randomUUID();
    private final UUID expAcct2Id = UUID.randomUUID();
    private final UUID payableAcctId = UUID.randomUUID();
    private final UUID bankAcctId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        claimService = new ExpenseClaimService(
                claimRepository, lineRepository, categoryRepository, employeeRepository, periodService, auditLogService);
        claimService.setAccountingRecordRepository(accountingRecordRepository);
        claimService.setReimbursementAllocationRepository(allocationRepository);

        accountingService = new ExpenseAccountingService(
                claimRepository, lineRepository, accountingRecordRepository, allocationRepository,
                employeeRepository, accountRepository, journalEntryRepository, doubleEntryEngine,
                periodService, auditLogService);

        reimbursementService = new ExpenseReimbursementService(
                claimRepository, accountingRecordRepository, allocationRepository,
                employeeRepository, accountRepository, voucherRepository, voucherService,
                periodService, auditLogService);
    }

    private Employee sampleEmployee(UUID linkedUserId) {
        Employee emp = new Employee();
        emp.setId(empId);
        emp.setOrganizationId(orgId);
        emp.setEmployeeCode("EMP-001");
        emp.setFirstName("Asha");
        emp.setLastName("Patil");
        emp.setUserId(linkedUserId);
        return emp;
    }

    private ExpenseClaim sampleClaim(ExpenseClaimStatus status, BigDecimal total) {
        ExpenseClaim c = new ExpenseClaim();
        c.setId(claimId);
        c.setOrganizationId(orgId);
        c.setEmployeeId(empId);
        c.setClaimNumber("EXP-202605-0001");
        c.setClaimDate(LocalDate.of(2026, 5, 10));
        c.setTotalAmount(total);
        c.setStatus(status);
        return c;
    }

    private ChartOfAccount sampleAccount(UUID id, String code, AccountType type, String subtype) {
        ChartOfAccount a = new ChartOfAccount();
        a.setId(id);
        a.setOrganizationId(orgId);
        a.setAccountCode(code);
        a.setAccountName(code + " Account");
        a.setAccountType(type);
        a.setAccountSubtype(subtype);
        a.setActive(true);
        return a;
    }

    @Test
    void approvalAndRejectionTransitions_preventSelfApprovalAndRequireRejectionReason() {
        ExpenseClaim submitted = sampleClaim(ExpenseClaimStatus.SUBMITTED, new BigDecimal("500.0000"));
        when(claimRepository.findByIdAndOrganizationIdForUpdate(claimId, orgId)).thenReturn(Optional.of(submitted));
        when(employeeRepository.findByIdAndOrganizationId(empId, orgId)).thenReturn(Optional.of(sampleEmployee(actorId)));

        // Employee cannot approve own claim
        assertThrows(IllegalArgumentException.class,
                () -> claimService.approveClaim(orgId, claimId, actorId, "self@test.in"));

        // Different reviewer succeeds
        UUID reviewerId = UUID.randomUUID();
        when(claimRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(lineRepository.findByOrganizationIdAndExpenseClaimIdOrderByDisplayOrderAsc(orgId, claimId)).thenReturn(List.of());
        when(categoryRepository.findByOrganizationIdOrderByCodeAsc(orgId)).thenReturn(List.of());

        ExpenseClaimResponse approved = claimService.approveClaim(orgId, claimId, reviewerId, "admin@test.in");
        assertEquals(ExpenseClaimStatus.APPROVED, approved.getStatus());
        assertEquals(reviewerId, approved.getApprovedBy());

        // Mandatory rejection reason
        assertThrows(IllegalArgumentException.class,
                () -> claimService.rejectClaim(orgId, claimId, "   ", reviewerId, "admin@test.in"));

        submitted.setStatus(ExpenseClaimStatus.SUBMITTED);
        ExpenseClaimResponse rejected = claimService.rejectClaim(orgId, claimId, "Missing receipt", reviewerId, "admin@test.in");
        assertEquals(ExpenseClaimStatus.REJECTED, rejected.getStatus());
        assertEquals("Missing receipt", rejected.getRejectionReason());
    }

    @Test
    void accrueClaim_groupsLinesByExpenseGlAccountAndCreatesBalancedJournalEntry() {
        ExpenseClaim claim = sampleClaim(ExpenseClaimStatus.APPROVED, new BigDecimal("1500.0000"));
        when(claimRepository.findByIdAndOrganizationIdForUpdate(claimId, orgId)).thenReturn(Optional.of(claim));
        when(accountingRecordRepository.existsByOrganizationIdAndExpenseClaimId(orgId, claimId)).thenReturn(false);

        ChartOfAccount payable = sampleAccount(payableAcctId, "2150", AccountType.LIABILITY, "CURRENT_LIABILITY");
        ChartOfAccount exp1 = sampleAccount(expAcct1Id, "5100", AccountType.EXPENSE, "OPERATING_EXPENSE");
        ChartOfAccount exp2 = sampleAccount(expAcct2Id, "5200", AccountType.EXPENSE, "OPERATING_EXPENSE");
        when(accountRepository.findById(payableAcctId)).thenReturn(Optional.of(payable));
        when(accountRepository.findById(expAcct1Id)).thenReturn(Optional.of(exp1));
        when(accountRepository.findById(expAcct2Id)).thenReturn(Optional.of(exp2));

        ExpenseClaimLine l1 = new ExpenseClaimLine();
        l1.setGlAccountId(expAcct1Id);
        l1.setAmount(new BigDecimal("400.0000"));
        ExpenseClaimLine l2 = new ExpenseClaimLine();
        l2.setGlAccountId(expAcct1Id);
        l2.setAmount(new BigDecimal("600.0000"));
        ExpenseClaimLine l3 = new ExpenseClaimLine();
        l3.setGlAccountId(expAcct2Id);
        l3.setAmount(new BigDecimal("500.0000"));
        when(lineRepository.findByOrganizationIdAndExpenseClaimIdOrderByDisplayOrderAsc(orgId, claimId))
                .thenReturn(List.of(l1, l2, l3));
        when(employeeRepository.findByIdAndOrganizationId(empId, orgId)).thenReturn(Optional.of(sampleEmployee(empUserId)));

        JournalEntryResponse jeResp = new JournalEntryResponse();
        jeResp.setId(UUID.randomUUID());
        jeResp.setEntryNumber("JE-202605-0001");
        when(doubleEntryEngine.createJournalEntry(eq(orgId), any(JournalEntryRequest.class), eq(actorId), eq("admin@test.in")))
                .thenReturn(jeResp);
        when(accountingRecordRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ExpenseAccountingRecord r = inv.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });
        when(claimRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(allocationRepository.sumEffectivePaidByClaim(orgId, claimId)).thenReturn(BigDecimal.ZERO);

        ExpenseAccrualRequest req = new ExpenseAccrualRequest();
        req.setPayableAccountId(payableAcctId);
        req.setPostingDate(LocalDate.of(2026, 5, 11));

        ExpenseAccountingRecordResponse resp = accountingService.accrueClaim(orgId, claimId, req, actorId, "admin@test.in");
        assertEquals(ExpenseAccountingStatus.POSTED, resp.getAccountingStatus());
        assertEquals(0, new BigDecimal("1500.0000").compareTo(resp.getAccruedAmount()));
        assertEquals(ExpenseClaimStatus.ACCRUED, claim.getStatus());

        ArgumentCaptor<JournalEntryRequest> jeCaptor = ArgumentCaptor.forClass(JournalEntryRequest.class);
        verify(doubleEntryEngine).createJournalEntry(eq(orgId), jeCaptor.capture(), eq(actorId), eq("admin@test.in"));
        JournalEntryRequest sentJe = jeCaptor.getValue();
        // 2 grouped expense debit lines + 1 payable credit line = 3 lines
        assertEquals(3, sentJe.getLines().size());
        BigDecimal sumDr = sentJe.getLines().stream().map(l -> l.getDebitAmount()).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal sumCr = sentJe.getLines().stream().map(l -> l.getCreditAmount()).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, sumDr.compareTo(sumCr));
        assertEquals(0, new BigDecimal("1500.0000").compareTo(sumDr));

        // Duplicate accrual rejected
        when(accountingRecordRepository.existsByOrganizationIdAndExpenseClaimId(orgId, claimId)).thenReturn(true);
        claim.setStatus(ExpenseClaimStatus.APPROVED);
        assertThrows(IllegalStateException.class,
                () -> accountingService.accrueClaim(orgId, claimId, req, actorId, "admin@test.in"));
    }

    @Test
    void partialAndFullReimbursement_overpaymentRejectedAndReconciliationCalculated() {
        ExpenseClaim claim = sampleClaim(ExpenseClaimStatus.ACCRUED, new BigDecimal("1000.0000"));
        ExpenseAccountingRecord accrual = new ExpenseAccountingRecord();
        accrual.setId(UUID.randomUUID());
        accrual.setOrganizationId(orgId);
        accrual.setExpenseClaimId(claimId);
        accrual.setPayableAccountId(payableAcctId);
        accrual.setAccruedAmount(new BigDecimal("1000.0000"));
        accrual.setAccountingStatus(ExpenseAccountingStatus.POSTED);

        ChartOfAccount bank = sampleAccount(bankAcctId, "1010", AccountType.ASSET, "BANK");

        when(claimRepository.findByIdAndOrganizationIdForUpdate(claimId, orgId)).thenReturn(Optional.of(claim));
        when(accountingRecordRepository.findByOrganizationIdAndExpenseClaimIdForUpdate(orgId, claimId))
                .thenReturn(Optional.of(accrual));
        when(accountRepository.findById(bankAcctId)).thenReturn(Optional.of(bank));
        when(employeeRepository.findByIdAndOrganizationId(empId, orgId)).thenReturn(Optional.of(sampleEmployee(empUserId)));

        // First partial payment: 400
        when(allocationRepository.sumEffectivePaidByClaim(orgId, claimId)).thenReturn(BigDecimal.ZERO);
        VoucherResponse v1 = new VoucherResponse();
        v1.setId(UUID.randomUUID());
        v1.setVoucherNumber("PAY-0001");
        when(voucherService.createAndPostVoucher(eq(orgId), any(VoucherRequest.class), eq(actorId), eq("admin@test.in")))
                .thenReturn(v1);
        when(allocationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(claimRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ExpenseReimbursementRequest r1 = new ExpenseReimbursementRequest();
        r1.setExpenseClaimId(claimId);
        r1.setPaymentAccountId(bankAcctId);
        r1.setPaymentAmount(new BigDecimal("400.00"));
        r1.setPaymentDate(LocalDate.of(2026, 5, 12));

        ExpenseReimbursementAllocationResponse a1 = reimbursementService.createReimbursement(orgId, r1, actorId, "admin@test.in");
        assertEquals(ExpenseReimbursementStatus.POSTED, a1.getStatus());
        assertEquals(ExpenseClaimStatus.PARTIALLY_PAID, claim.getStatus());

        // Overpayment attempt: 700 when only 600 remains
        when(allocationRepository.sumEffectivePaidByClaim(orgId, claimId)).thenReturn(new BigDecimal("400.0000"));
        ExpenseReimbursementRequest overReq = new ExpenseReimbursementRequest();
        overReq.setExpenseClaimId(claimId);
        overReq.setPaymentAccountId(bankAcctId);
        overReq.setPaymentAmount(new BigDecimal("700.00"));
        overReq.setPaymentDate(LocalDate.of(2026, 5, 13));
        assertThrows(IllegalArgumentException.class,
                () -> reimbursementService.createReimbursement(orgId, overReq, actorId, "admin@test.in"));

        // Final payment: 600 -> PAID
        ExpenseReimbursementRequest r2 = new ExpenseReimbursementRequest();
        r2.setExpenseClaimId(claimId);
        r2.setPaymentAccountId(bankAcctId);
        r2.setPaymentAmount(new BigDecimal("600.00"));
        r2.setPaymentDate(LocalDate.of(2026, 5, 14));
        reimbursementService.createReimbursement(orgId, r2, actorId, "admin@test.in");
        assertEquals(ExpenseClaimStatus.PAID, claim.getStatus());

        // Reconciliation summary check
        when(claimRepository.findByIdAndOrganizationId(claimId, orgId)).thenReturn(Optional.of(claim));
        when(accountingRecordRepository.findByOrganizationIdAndExpenseClaimId(orgId, claimId)).thenReturn(Optional.of(accrual));
        when(allocationRepository.sumEffectivePaidByClaim(orgId, claimId)).thenReturn(new BigDecimal("1000.0000"));

        ExpenseReconciliationSummaryResponse summary = reimbursementService.getReconciliationSummary(orgId, claimId);
        assertEquals(0, new BigDecimal("1000.0000").compareTo(summary.getAccruedAmount()));
        assertEquals(0, new BigDecimal("1000.0000").compareTo(summary.getTotalPaidAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.getOutstandingPayable()));
    }

    @Test
    void reverseAccrual_blockedWhenActivePaymentsExistAndIdempotentAfterReversal() {
        ExpenseClaim claim = sampleClaim(ExpenseClaimStatus.ACCRUED, new BigDecimal("500.0000"));
        ExpenseAccountingRecord accrual = new ExpenseAccountingRecord();
        accrual.setId(UUID.randomUUID());
        accrual.setOrganizationId(orgId);
        accrual.setExpenseClaimId(claimId);
        accrual.setJournalEntryId(UUID.randomUUID());
        accrual.setPayableAccountId(payableAcctId);
        accrual.setAccruedAmount(new BigDecimal("500.0000"));
        accrual.setAccountingStatus(ExpenseAccountingStatus.POSTED);

        when(claimRepository.findByIdAndOrganizationIdForUpdate(claimId, orgId)).thenReturn(Optional.of(claim));
        when(accountingRecordRepository.findByOrganizationIdAndExpenseClaimIdForUpdate(orgId, claimId))
                .thenReturn(Optional.of(accrual));
        when(allocationRepository.existsByOrganizationIdAndExpenseClaimIdAndStatus(
                orgId, claimId, ExpenseReimbursementStatus.POSTED)).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> accountingService.reverseAccrual(orgId, claimId, "Wrong period", actorId, "admin@test.in"));

        // Once active payments are reversed, accrual reversal succeeds
        when(allocationRepository.existsByOrganizationIdAndExpenseClaimIdAndStatus(
                orgId, claimId, ExpenseReimbursementStatus.POSTED)).thenReturn(false);
        when(accountingRecordRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(accountingRecordRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(claimRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        JournalEntryResponse revJe = new JournalEntryResponse();
        revJe.setId(UUID.randomUUID());
        revJe.setEntryNumber("JE-REV-0001");
        when(doubleEntryEngine.reverseJournalEntry(eq(orgId), eq(accrual.getJournalEntryId()), eq("Wrong period"), eq(actorId), eq("admin@test.in")))
                .thenReturn(revJe);

        ExpenseAccountingRecordResponse reversed = accountingService.reverseAccrual(
                orgId, claimId, "Wrong period", actorId, "admin@test.in");
        assertEquals(ExpenseAccountingStatus.REVERSED, reversed.getAccountingStatus());
        assertEquals(ExpenseClaimStatus.APPROVED, claim.getStatus());

        // Second reversal rejected (idempotent guard)
        assertThrows(IllegalStateException.class,
                () -> accountingService.reverseAccrual(orgId, claimId, "Again", actorId, "admin@test.in"));
    }
}
