package com.virtualca.service.hr;

import com.virtualca.dto.hr.ExpenseCategoryRequest;
import com.virtualca.dto.hr.ExpenseCategoryResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.hr.ExpenseCategory;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.hr.ExpenseCategoryRepository;
import com.virtualca.repository.hr.ExpenseClaimLineRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class ExpenseCategoryService {

    private final ExpenseCategoryRepository categoryRepository;
    private final ExpenseClaimLineRepository claimLineRepository;
    private final ChartOfAccountRepository accountRepository;
    private final AuditLogService auditLogService;

    public ExpenseCategoryService(ExpenseCategoryRepository categoryRepository,
                                  ExpenseClaimLineRepository claimLineRepository,
                                  ChartOfAccountRepository accountRepository,
                                  AuditLogService auditLogService) {
        this.categoryRepository = categoryRepository;
        this.claimLineRepository = claimLineRepository;
        this.accountRepository = accountRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<ExpenseCategoryResponse> list(UUID organizationId, Boolean activeOnly) {
        List<ExpenseCategory> list = Boolean.TRUE.equals(activeOnly)
                ? categoryRepository.findByOrganizationIdAndActiveTrueOrderByCodeAsc(organizationId)
                : categoryRepository.findByOrganizationIdOrderByCodeAsc(organizationId);
        return list.stream().map(c -> toResponse(c, resolveAccount(organizationId, c.getGlAccountId()))).toList();
    }

    @Transactional(readOnly = true)
    public ExpenseCategoryResponse getById(UUID organizationId, UUID categoryId) {
        ExpenseCategory c = categoryRepository.findByIdAndOrganizationId(categoryId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense category not found"));
        return toResponse(c, resolveAccount(organizationId, c.getGlAccountId()));
    }

    @Transactional
    public ExpenseCategoryResponse create(UUID organizationId, ExpenseCategoryRequest request,
                                        UUID actorUserId, String actorEmail) {
        String code = request.getCode().trim().toUpperCase();
        if (categoryRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)) {
            throw new IllegalArgumentException("Expense category code already exists: " + code);
        }
        validateLimits(request);
        ChartOfAccount gl = validateExpenseAccount(organizationId, request.getGlAccountId());

        ExpenseCategory cat = new ExpenseCategory();
        cat.setOrganizationId(organizationId);
        cat.setCode(code);
        cat.setName(request.getName().trim());
        cat.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        cat.setGlAccountId(gl.getId());
        cat.setPerClaimLimit(request.getPerClaimLimit());
        cat.setMonthlyLimit(request.getMonthlyLimit());
        cat.setActive(request.isActive());
        cat.setCreatedBy(actorUserId);

        ExpenseCategory saved = categoryRepository.save(cat);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EXPENSE_CATEGORY_CREATED",
                "Created expense category " + saved.getCode());
        return toResponse(saved, gl);
    }

    @Transactional
    public ExpenseCategoryResponse update(UUID organizationId, UUID categoryId, ExpenseCategoryRequest request,
                                        UUID actorUserId, String actorEmail) {
        ExpenseCategory cat = categoryRepository.findByIdAndOrganizationIdForUpdate(categoryId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense category not found"));
        String code = request.getCode().trim().toUpperCase();
        if (categoryRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, code, categoryId)) {
            throw new IllegalArgumentException("Expense category code already exists: " + code);
        }
        validateLimits(request);
        ChartOfAccount gl = validateExpenseAccount(organizationId, request.getGlAccountId());

        cat.setCode(code);
        cat.setName(request.getName().trim());
        cat.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        cat.setGlAccountId(gl.getId());
        cat.setPerClaimLimit(request.getPerClaimLimit());
        cat.setMonthlyLimit(request.getMonthlyLimit());
        cat.setActive(request.isActive());

        ExpenseCategory saved = categoryRepository.save(cat);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EXPENSE_CATEGORY_UPDATED",
                "Updated expense category " + saved.getCode());
        return toResponse(saved, gl);
    }

    @Transactional
    public ExpenseCategoryResponse setActive(UUID organizationId, UUID categoryId, boolean active,
                                           UUID actorUserId, String actorEmail) {
        ExpenseCategory cat = categoryRepository.findByIdAndOrganizationIdForUpdate(categoryId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense category not found"));
        cat.setActive(active);
        ExpenseCategory saved = categoryRepository.save(cat);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail,
                active ? "EXPENSE_CATEGORY_ACTIVATED" : "EXPENSE_CATEGORY_DEACTIVATED",
                (active ? "Activated" : "Deactivated") + " expense category " + saved.getCode());
        return toResponse(saved, resolveAccount(organizationId, saved.getGlAccountId()));
    }

    @Transactional
    public void delete(UUID organizationId, UUID categoryId, UUID actorUserId, String actorEmail) {
        ExpenseCategory cat = categoryRepository.findByIdAndOrganizationIdForUpdate(categoryId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense category not found"));
        if (claimLineRepository.existsByOrganizationIdAndExpenseCategoryId(organizationId, categoryId)) {
            throw new IllegalStateException("Cannot delete expense category referenced by existing expense claims");
        }
        categoryRepository.delete(cat);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EXPENSE_CATEGORY_DELETED",
                "Deleted expense category " + cat.getCode());
    }

    private void validateLimits(ExpenseCategoryRequest req) {
        if (req.getPerClaimLimit() != null && req.getPerClaimLimit().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Per-claim limit cannot be negative");
        }
        if (req.getMonthlyLimit() != null && req.getMonthlyLimit().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Monthly limit cannot be negative");
        }
    }

    private ChartOfAccount validateExpenseAccount(UUID organizationId, UUID accountId) {
        ChartOfAccount acct = accountRepository.findById(accountId)
                .orElseThrow(() -> new IllegalArgumentException("Expense GL account not found"));
        if (!organizationId.equals(acct.getOrganizationId())) {
            throw new IllegalArgumentException("Expense GL account does not belong to this organization");
        }
        if (!acct.isActive()) {
            throw new IllegalArgumentException("Expense GL account " + acct.getAccountCode() + " is inactive");
        }
        if (acct.getAccountType() != AccountType.EXPENSE) {
            throw new IllegalArgumentException("Expense category GL account must have type EXPENSE");
        }
        return acct;
    }

    private ChartOfAccount resolveAccount(UUID organizationId, UUID accountId) {
        return accountRepository.findById(accountId)
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .orElse(null);
    }

    private ExpenseCategoryResponse toResponse(ExpenseCategory c, ChartOfAccount gl) {
        ExpenseCategoryResponse r = new ExpenseCategoryResponse();
        r.setId(c.getId());
        r.setOrganizationId(c.getOrganizationId());
        r.setCode(c.getCode());
        r.setName(c.getName());
        r.setDescription(c.getDescription());
        r.setGlAccountId(c.getGlAccountId());
        r.setGlAccountCode(gl != null ? gl.getAccountCode() : null);
        r.setGlAccountName(gl != null ? gl.getAccountName() : null);
        r.setPerClaimLimit(c.getPerClaimLimit());
        r.setMonthlyLimit(c.getMonthlyLimit());
        r.setActive(c.isActive());
        r.setCreatedAt(c.getCreatedAt());
        r.setUpdatedAt(c.getUpdatedAt());
        return r;
    }
}
