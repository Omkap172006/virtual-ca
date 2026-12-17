package com.virtualca.service.hr;

import com.virtualca.dto.hr.SalaryComponentRequest;
import com.virtualca.dto.hr.SalaryComponentResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.hr.SalaryCalculationMethod;
import com.virtualca.model.hr.SalaryComponent;
import com.virtualca.model.hr.SalaryComponentCategory;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.hr.SalaryComponentRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class SalaryComponentService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final SalaryComponentRepository componentRepository;
    private final ChartOfAccountRepository accountRepository;
    private final OrganizationRepository organizationRepository;
    private final AuditLogService auditLogService;

    public SalaryComponentService(SalaryComponentRepository componentRepository,
                                  ChartOfAccountRepository accountRepository,
                                  OrganizationRepository organizationRepository,
                                  AuditLogService auditLogService) {
        this.componentRepository = componentRepository;
        this.accountRepository = accountRepository;
        this.organizationRepository = organizationRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<SalaryComponentResponse> listComponents(UUID organizationId, Boolean activeOnly) {
        ensureActiveOrg(organizationId);
        List<SalaryComponent> list = Boolean.TRUE.equals(activeOnly)
                ? componentRepository.findByOrganizationIdAndActiveTrueOrderByCodeAsc(organizationId)
                : componentRepository.findByOrganizationIdOrderByCodeAsc(organizationId);
        Map<UUID, ChartOfAccount> accounts = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(ChartOfAccount::getId, a -> a, (a, b) -> a));
        return list.stream().map(c -> toResponse(c, accounts.get(c.getGlAccountId()))).toList();
    }

    @Transactional(readOnly = true)
    public SalaryComponentResponse getComponent(UUID organizationId, UUID id) {
        ensureActiveOrg(organizationId);
        SalaryComponent c = componentRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary component not found"));
        ChartOfAccount coa = resolveAccountForRead(organizationId, c.getGlAccountId());
        return toResponse(c, coa);
    }

    @Transactional
    public SalaryComponentResponse createComponent(UUID organizationId, SalaryComponentRequest request,
                                                   UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        String code = normalizeCode(request.getCode());
        if (componentRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)) {
            throw new IllegalArgumentException("Salary component code already exists: " + code);
        }

        validateDefaults(request.getCalculationMethod(), request.getDefaultAmount(), request.getDefaultPercentage());
        ChartOfAccount glAccount = validateGlAccount(organizationId, request.getCategory(), request.getGlAccountId());

        SalaryComponent c = new SalaryComponent();
        c.setOrganizationId(organizationId);
        c.setCode(code);
        c.setName(request.getName().trim());
        c.setDescription(trimToNull(request.getDescription()));
        c.setCategory(request.getCategory());
        c.setCalculationMethod(request.getCalculationMethod());
        c.setDefaultAmount(request.getCalculationMethod() == SalaryCalculationMethod.FIXED ? request.getDefaultAmount() : null);
        c.setDefaultPercentage(request.getCalculationMethod() == SalaryCalculationMethod.PERCENT_OF_BASIC ? request.getDefaultPercentage() : null);
        c.setTaxable(request.getTaxable() == null || request.getTaxable());
        c.setActive(request.getActive() == null || request.getActive());
        c.setGlAccountId(glAccount != null ? glAccount.getId() : null);
        c.setCreatedBy(actorUserId);
        c.setUpdatedBy(actorUserId);

        SalaryComponent saved = componentRepository.save(c);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_SALARY_COMPONENT_CREATED",
                "Created salary component " + saved.getCode() + " (" + saved.getCategory() + ")");
        return toResponse(saved, glAccount);
    }

    @Transactional
    public SalaryComponentResponse updateComponent(UUID organizationId, UUID id, SalaryComponentRequest request,
                                                   UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        SalaryComponent c = componentRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary component not found"));

        String code = normalizeCode(request.getCode());
        if (componentRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, code, id)) {
            throw new IllegalArgumentException("Salary component code already exists: " + code);
        }

        validateDefaults(request.getCalculationMethod(), request.getDefaultAmount(), request.getDefaultPercentage());
        ChartOfAccount glAccount = validateGlAccount(organizationId, request.getCategory(), request.getGlAccountId());

        c.setCode(code);
        c.setName(request.getName().trim());
        c.setDescription(trimToNull(request.getDescription()));
        c.setCategory(request.getCategory());
        c.setCalculationMethod(request.getCalculationMethod());
        c.setDefaultAmount(request.getCalculationMethod() == SalaryCalculationMethod.FIXED ? request.getDefaultAmount() : null);
        c.setDefaultPercentage(request.getCalculationMethod() == SalaryCalculationMethod.PERCENT_OF_BASIC ? request.getDefaultPercentage() : null);
        if (request.getTaxable() != null) {
            c.setTaxable(request.getTaxable());
        }
        if (request.getActive() != null) {
            c.setActive(request.getActive());
        }
        c.setGlAccountId(glAccount != null ? glAccount.getId() : null);
        c.setUpdatedBy(actorUserId);

        SalaryComponent saved = componentRepository.save(c);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_SALARY_COMPONENT_UPDATED",
                "Updated salary component " + saved.getCode() + " (active=" + saved.isActive() + ")");
        return toResponse(saved, glAccount);
    }

    @Transactional
    public SalaryComponentResponse setActive(UUID organizationId, UUID id, boolean active,
                                             UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        SalaryComponent c = componentRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary component not found"));
        c.setActive(active);
        c.setUpdatedBy(actorUserId);
        SalaryComponent saved = componentRepository.save(c);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_SALARY_COMPONENT_STATUS_CHANGED",
                "Set salary component " + saved.getCode() + " active=" + active);
        return toResponse(saved, resolveAccountForRead(organizationId, saved.getGlAccountId()));
    }

    private void validateDefaults(SalaryCalculationMethod method, BigDecimal amount, BigDecimal pct) {
        if (method == SalaryCalculationMethod.FIXED) {
            if (amount != null && amount.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Default amount must be non-negative");
            }
            if (pct != null) {
                throw new IllegalArgumentException("Default percentage must not be set for FIXED calculation method");
            }
        } else {
            if (pct != null && (pct.compareTo(BigDecimal.ZERO) < 0 || pct.compareTo(HUNDRED) > 0)) {
                throw new IllegalArgumentException("Default percentage must be between 0 and 100");
            }
            if (amount != null) {
                throw new IllegalArgumentException("Default amount must not be set for PERCENT_OF_BASIC calculation method");
            }
        }
    }

    private ChartOfAccount validateGlAccount(UUID organizationId, SalaryComponentCategory category, UUID glAccountId) {
        if (glAccountId == null) {
            return null;
        }
        ChartOfAccount coa = accountRepository.findById(glAccountId)
                .filter(a -> a.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new IllegalArgumentException("GL account not found in active organization"));
        if (!coa.isActive()) {
            throw new IllegalStateException("Selected GL account is inactive: " + coa.getAccountCode());
        }
        AccountType type = coa.getAccountType();
        switch (category) {
            case EARNING -> {
                if (type != AccountType.EXPENSE) {
                    throw new IllegalArgumentException("EARNING salary components must map to an EXPENSE account");
                }
            }
            case DEDUCTION -> {
                if (type != AccountType.LIABILITY) {
                    throw new IllegalArgumentException("DEDUCTION salary components must map to a LIABILITY account");
                }
            }
            case EMPLOYER_CONTRIBUTION -> {
                if (type != AccountType.EXPENSE && type != AccountType.LIABILITY) {
                    throw new IllegalArgumentException(
                            "EMPLOYER_CONTRIBUTION salary components must map to an EXPENSE or LIABILITY account");
                }
            }
        }
        return coa;
    }

    private ChartOfAccount resolveAccountForRead(UUID organizationId, UUID glAccountId) {
        if (glAccountId == null) return null;
        return accountRepository.findById(glAccountId)
                .filter(a -> a.getOrganizationId().equals(organizationId))
                .orElse(null);
    }

    private void ensureActiveOrg(UUID organizationId) {
        boolean active = organizationRepository.findById(organizationId)
                .map(Organization::isActive)
                .orElse(false);
        if (!active) {
            throw new ResourceNotFoundException("Organization not found or inactive");
        }
    }

    private static String normalizeCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Salary component code is required");
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private static String trimToNull(String v) {
        return (v == null || v.isBlank()) ? null : v.trim();
    }

    public static SalaryComponentResponse toResponse(SalaryComponent c, ChartOfAccount coa) {
        SalaryComponentResponse r = new SalaryComponentResponse();
        r.setId(c.getId());
        r.setOrganizationId(c.getOrganizationId());
        r.setCode(c.getCode());
        r.setName(c.getName());
        r.setDescription(c.getDescription());
        r.setCategory(c.getCategory());
        r.setCalculationMethod(c.getCalculationMethod());
        r.setDefaultAmount(c.getDefaultAmount());
        r.setDefaultPercentage(c.getDefaultPercentage());
        r.setTaxable(c.isTaxable());
        r.setActive(c.isActive());
        r.setGlAccountId(c.getGlAccountId());
        if (coa != null) {
            r.setGlAccountCode(coa.getAccountCode());
            r.setGlAccountName(coa.getAccountName());
        }
        r.setCreatedAt(c.getCreatedAt());
        r.setUpdatedAt(c.getUpdatedAt());
        return r;
    }
}
