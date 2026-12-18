package com.virtualca.service.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.hr.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.AccountingPeriodService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseManagementUnitTest {

    @Mock private ExpenseCategoryRepository categoryRepository;
    @Mock private ExpenseClaimRepository claimRepository;
    @Mock private ExpenseClaimLineRepository lineRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private ChartOfAccountRepository accountRepository;
    @Mock private AccountingPeriodService periodService;
    @Mock private AuditLogService auditLogService;

    private ExpenseCategoryService categoryService;
    private ExpenseClaimService claimService;

    private final UUID orgId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private final UUID empId = UUID.randomUUID();
    private final UUID expAcctId = UUID.randomUUID();
    private final UUID catId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        categoryService = new ExpenseCategoryService(categoryRepository, lineRepository, accountRepository, auditLogService);
        claimService = new ExpenseClaimService(claimRepository, lineRepository, categoryRepository, employeeRepository, periodService, auditLogService);
    }

    @Test
    void categoryValidation_rejectsNonExpenseAccountAndReferencedDeletion() {
        ChartOfAccount assetAcct = new ChartOfAccount();
        assetAcct.setId(expAcctId);
        assetAcct.setOrganizationId(orgId);
        assetAcct.setAccountType(AccountType.ASSET);
        assetAcct.setActive(true);

        when(accountRepository.findById(expAcctId)).thenReturn(Optional.of(assetAcct));

        ExpenseCategoryRequest req = new ExpenseCategoryRequest();
        req.setCode("TRAVEL");
        req.setName("Travel");
        req.setGlAccountId(expAcctId);
        assertThrows(IllegalArgumentException.class,
                () -> categoryService.create(orgId, req, actorId, "owner@test.in"));

        ExpenseCategory cat = new ExpenseCategory();
        cat.setId(catId);
        cat.setOrganizationId(orgId);
        cat.setCode("TRAVEL");
        when(categoryRepository.findByIdAndOrganizationIdForUpdate(catId, orgId)).thenReturn(Optional.of(cat));
        when(lineRepository.existsByOrganizationIdAndExpenseCategoryId(orgId, catId)).thenReturn(true);
        assertThrows(IllegalStateException.class,
                () -> categoryService.delete(orgId, catId, actorId, "owner@test.in"));
    }

    @Test
    void claimCreation_calculatesServerSideTotal_and_enforcesLimitsAndClosedPeriod() {
        Employee emp = new Employee();
        emp.setId(empId);
        emp.setOrganizationId(orgId);
        emp.setEmployeeCode("EMP-1");
        emp.setFirstName("Aarav");
        emp.setLastName("K");

        ExpenseCategory cat = new ExpenseCategory();
        cat.setId(catId);
        cat.setOrganizationId(orgId);
        cat.setCode("MEALS");
        cat.setName("Meals");
        cat.setGlAccountId(expAcctId);
        cat.setPerClaimLimit(new BigDecimal("5000"));
        cat.setMonthlyLimit(new BigDecimal("8000"));
        cat.setActive(true);

        when(employeeRepository.findByIdAndOrganizationId(empId, orgId)).thenReturn(Optional.of(emp));
        when(categoryRepository.findByIdAndOrganizationId(catId, orgId)).thenReturn(Optional.of(cat));
        when(claimRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ExpenseClaim c = inv.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });
        when(claimRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(lineRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(lineRepository.sumEmployeeCategorySpendInPeriodExcludingClaim(any(), any(), any(), any(), any(), any()))
                .thenReturn(BigDecimal.ZERO);

        ExpenseClaimLineRequest l1 = new ExpenseClaimLineRequest();
        l1.setExpenseCategoryId(catId); l1.setExpenseDate(LocalDate.of(2026, 4, 5));
        l1.setAmount(new BigDecimal("1200.50"));

        ExpenseClaimLineRequest l2 = new ExpenseClaimLineRequest();
        l2.setExpenseCategoryId(catId); l2.setExpenseDate(LocalDate.of(2026, 4, 6));
        l2.setAmount(new BigDecimal("800.25"));

        ExpenseClaimRequest req = new ExpenseClaimRequest();
        req.setEmployeeId(empId);
        req.setClaimDate(LocalDate.of(2026, 4, 10));
        req.setLines(List.of(l1, l2));

        ExpenseClaimResponse resp = claimService.createDraft(orgId, req, actorId, "emp@test.in");
        assertEquals(new BigDecimal("2000.7500"), resp.getTotalAmount());
        assertEquals(ExpenseClaimStatus.DRAFT, resp.getStatus());

        // Exceeds per-claim limit
        l1.setAmount(new BigDecimal("5500"));
        assertThrows(IllegalArgumentException.class,
                () -> claimService.createDraft(orgId, req, actorId, "emp@test.in"));

        // Exceeds monthly limit
        l1.setAmount(new BigDecimal("4000"));
        when(lineRepository.sumEmployeeCategorySpendInPeriodExcludingClaim(any(), any(), any(), any(), any(), any()))
                .thenReturn(new BigDecimal("4500"));
        assertThrows(IllegalArgumentException.class,
                () -> claimService.createDraft(orgId, req, actorId, "emp@test.in"));
    }

    @Test
    void submitClaim_rejectsNonDraftAndClosedPeriod() {
        ExpenseClaim submitted = new ExpenseClaim();
        submitted.setId(UUID.randomUUID());
        submitted.setOrganizationId(orgId);
        submitted.setStatus(ExpenseClaimStatus.SUBMITTED);
        when(claimRepository.findByIdAndOrganizationIdForUpdate(submitted.getId(), orgId)).thenReturn(Optional.of(submitted));

        assertThrows(IllegalStateException.class,
                () -> claimService.submitClaim(orgId, submitted.getId(), actorId, "emp@test.in"));

        ExpenseClaim draft = new ExpenseClaim();
        draft.setId(UUID.randomUUID());
        draft.setOrganizationId(orgId);
        draft.setClaimDate(LocalDate.of(2026, 3, 15));
        draft.setStatus(ExpenseClaimStatus.DRAFT);
        when(claimRepository.findByIdAndOrganizationIdForUpdate(draft.getId(), orgId)).thenReturn(Optional.of(draft));
        doThrow(new IllegalStateException("Closed period")).when(periodService).validatePeriodIsOpenForDate(orgId, draft.getClaimDate());

        assertThrows(IllegalStateException.class,
                () -> claimService.submitClaim(orgId, draft.getId(), actorId, "emp@test.in"));
    }
}
