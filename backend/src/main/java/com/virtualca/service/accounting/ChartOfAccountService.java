package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.ApplyTemplateResult;
import com.virtualca.dto.accounting.ChartOfAccountRequest;
import com.virtualca.dto.accounting.ChartOfAccountResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.accounting.NormalBalance;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ChartOfAccountService {

    private final ChartOfAccountRepository repository;
    private final IndustryTemplateService templateService;
    private final AuditLogService auditLogService;

    public ChartOfAccountService(ChartOfAccountRepository repository,
                                 IndustryTemplateService templateService,
                                 AuditLogService auditLogService) {
        this.repository = repository;
        this.templateService = templateService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public List<ChartOfAccountResponse> initializeForOrganization(UUID organizationId, String industry,
                                                                 UUID actorUserId, String actorEmail) {
        if (!repository.existsByOrganizationId(organizationId)) {
            List<ChartOfAccount> accounts = templateService.buildAccountsForOrganization(organizationId, industry);
            List<ChartOfAccount> saved = repository.saveAll(accounts);
            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "COA_INITIALIZED",
                    "Chart of Accounts initialized with template: " + (industry != null ? industry : "General Business"));
            return saved.stream().map(this::mapToResponse).collect(Collectors.toList());
        }
        return getAccounts(organizationId);
    }

    @Transactional(readOnly = true)
    public List<ChartOfAccountResponse> getAccounts(UUID organizationId) {
        return repository.findByOrganizationIdOrderByAccountCodeAsc(organizationId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ChartOfAccountResponse> getActiveAccounts(UUID organizationId) {
        return repository.findByOrganizationIdAndIsActiveTrueOrderByAccountCodeAsc(organizationId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ChartOfAccountResponse getAccountById(UUID organizationId, UUID accountId) {
        ChartOfAccount account = repository.findById(accountId)
                .filter(a -> a.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + accountId));
        return mapToResponse(account);
    }

    @Transactional
    public ChartOfAccountResponse createAccount(UUID organizationId, ChartOfAccountRequest request,
                                                UUID actorUserId, String actorEmail) {
        if (repository.existsByOrganizationIdAndAccountCode(organizationId, request.getAccountCode().trim())) {
            throw new IllegalArgumentException("Account with code '" + request.getAccountCode() + "' already exists");
        }

        if (request.getParentAccountId() != null) {
            validateParentAccount(organizationId, null, request.getParentAccountId());
        }

        NormalBalance normalBalance = request.getNormalBalance() != null
                ? request.getNormalBalance()
                : request.getAccountType().getDefaultNormalBalance();

        BigDecimal openingBalance = request.getOpeningBalance() != null ? request.getOpeningBalance() : BigDecimal.ZERO;

        ChartOfAccount account = ChartOfAccount.builder()
                .organizationId(organizationId)
                .accountCode(request.getAccountCode().trim())
                .accountName(request.getAccountName().trim())
                .accountType(request.getAccountType())
                .accountSubtype(request.getAccountSubtype())
                .parentAccountId(request.getParentAccountId())
                .description(request.getDescription())
                .normalBalance(normalBalance)
                .openingBalance(openingBalance)
                .currentBalance(openingBalance)
                .isActive(true)
                .isSystemAccount(false)
                .build();

        ChartOfAccount saved = repository.save(account);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "ACCOUNT_CREATED",
                "Created account " + saved.getAccountCode() + " - " + saved.getAccountName());

        return mapToResponse(saved);
    }

    @Transactional
    public ChartOfAccountResponse updateAccount(UUID organizationId, UUID accountId, ChartOfAccountRequest request,
                                                UUID actorUserId, String actorEmail) {
        ChartOfAccount account = repository.findById(accountId)
                .filter(a -> a.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + accountId));

        String newCode = request.getAccountCode().trim();
        if (!account.getAccountCode().equalsIgnoreCase(newCode) &&
                repository.existsByOrganizationIdAndAccountCode(organizationId, newCode)) {
            throw new IllegalArgumentException("Account with code '" + newCode + "' already exists");
        }

        if (request.getParentAccountId() != null) {
            validateParentAccount(organizationId, accountId, request.getParentAccountId());
        }

        account.setAccountCode(newCode);
        account.setAccountName(request.getAccountName().trim());
        if (request.getAccountType() != null) {
            account.setAccountType(request.getAccountType());
        }
        account.setDescription(request.getDescription());
        account.setAccountSubtype(request.getAccountSubtype());
        account.setParentAccountId(request.getParentAccountId());

        ChartOfAccount saved = repository.save(account);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "ACCOUNT_UPDATED",
                "Updated account " + saved.getAccountCode() + " - " + saved.getAccountName());

        return mapToResponse(saved);
    }

    private void validateParentAccount(UUID organizationId, UUID accountId, UUID parentAccountId) {
        if (accountId != null && accountId.equals(parentAccountId)) {
            throw new IllegalArgumentException("Circular account hierarchy detected: an account cannot be its own parent");
        }

        ChartOfAccount parent = repository.findById(parentAccountId)
                .filter(p -> p.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new IllegalArgumentException("Parent account not found or does not belong to this organization"));

        Set<UUID> visited = new HashSet<>();
        if (accountId != null) {
            visited.add(accountId);
        }
        visited.add(parent.getId());

        UUID ancestorId = parent.getParentAccountId();
        while (ancestorId != null) {
            if (accountId != null && ancestorId.equals(accountId)) {
                throw new IllegalArgumentException("Circular account hierarchy detected: account cannot be an ancestor of itself");
            }
            if (!visited.add(ancestorId)) {
                throw new IllegalArgumentException("Circular account hierarchy detected in parent chain");
            }
            Optional<ChartOfAccount> ancestorOpt = repository.findById(ancestorId);
            if (ancestorOpt.isEmpty() || !ancestorOpt.get().getOrganizationId().equals(organizationId)) {
                break;
            }
            ancestorId = ancestorOpt.get().getParentAccountId();
        }
    }

    @Transactional
    public void deactivateAccount(UUID organizationId, UUID accountId, UUID actorUserId, String actorEmail) {
        ChartOfAccount account = repository.findById(accountId)
                .filter(a -> a.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + accountId));

        account.setActive(false);
        repository.save(account);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "ACCOUNT_DEACTIVATED",
                "Deactivated account " + account.getAccountCode() + " - " + account.getAccountName());
    }

    @Transactional
    public void deleteAccount(UUID organizationId, UUID accountId, UUID actorUserId, String actorEmail) {
        ChartOfAccount account = repository.findById(accountId)
                .filter(a -> a.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + accountId));

        if (repository.existsByParentAccountId(accountId)) {
            throw new IllegalStateException("Cannot delete account because child sub-accounts depend on it. Please reassign or delete sub-accounts first.");
        }

        long transactionCount = repository.countJournalLinesUsingAccount(accountId);
        if (transactionCount > 0) {
            throw new IllegalStateException("Cannot delete account containing posted transactions (" +
                    transactionCount + " lines). You can deactivate it instead.");
        }

        repository.delete(account);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "ACCOUNT_DELETED",
                "Deleted account " + account.getAccountCode() + " - " + account.getAccountName());
    }

    @Transactional
    public ApplyTemplateResult applyTemplate(UUID organizationId, String templateId, UUID actorUserId, String actorEmail) {
        IndustryTemplateService.IndustryInfo info = templateService.findIndustryInfo(templateId);
        List<IndustryTemplateService.AccountDef> defs = templateService.getTemplateAccounts(info.id());

        List<ChartOfAccount> existing = repository.findByOrganizationIdOrderByAccountCodeAsc(organizationId);
        Set<String> existingCodes = existing.stream()
                .map(a -> a.getAccountCode().trim().toUpperCase())
                .collect(Collectors.toSet());

        List<ChartOfAccount> toAdd = new ArrayList<>();
        for (IndustryTemplateService.AccountDef def : defs) {
            if (!existingCodes.contains(def.code().trim().toUpperCase())) {
                ChartOfAccount account = ChartOfAccount.builder()
                        .organizationId(organizationId)
                        .accountCode(def.code())
                        .accountName(def.name())
                        .accountType(def.type())
                        .accountSubtype(def.subtype())
                        .normalBalance(def.normalBalance())
                        .description(def.description())
                        .openingBalance(BigDecimal.ZERO)
                        .currentBalance(BigDecimal.ZERO)
                        .isActive(true)
                        .isSystemAccount(true)
                        .build();
                toAdd.add(account);
            }
        }

        if (!toAdd.isEmpty()) {
            repository.saveAll(toAdd);
        }

        int skipped = defs.size() - toAdd.size();
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "TEMPLATE_APPLIED",
                "Applied template '" + info.name() + "'. Added " + toAdd.size() +
                        " accounts (" + skipped + " skipped as already existing). Total accounts: " + (existing.size() + toAdd.size()));

        String msg = String.format("Template '%s' applied: %d accounts added, %d existing accounts preserved.",
                info.name(), toAdd.size(), skipped);

        return new ApplyTemplateResult(info.id(), info.name(), toAdd.size(), skipped, existing.size() + toAdd.size(), msg);
    }

    public ChartOfAccountResponse mapToResponse(ChartOfAccount a) {
        return new ChartOfAccountResponse(
                a.getId(),
                a.getOrganizationId(),
                a.getAccountCode(),
                a.getAccountName(),
                a.getAccountType(),
                a.getAccountSubtype(),
                a.getParentAccountId(),
                a.getDescription(),
                a.getNormalBalance(),
                a.getOpeningBalance(),
                a.getCurrentBalance(),
                a.isActive(),
                a.isSystemAccount(),
                a.getCreatedAt(),
                a.getUpdatedAt()
        );
    }
}

