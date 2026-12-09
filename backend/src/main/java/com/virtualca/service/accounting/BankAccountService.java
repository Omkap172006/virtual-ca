package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.banking.BankAccountCreateRequest;
import com.virtualca.dto.accounting.banking.BankAccountResponse;
import com.virtualca.dto.accounting.banking.BankAccountUpdateRequest;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.BankAccountRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.JournalEntryLineRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BankAccountService {

    private static final int SCALE = 4;

    private final BankAccountRepository bankAccountRepository;
    private final ChartOfAccountRepository accountRepository;
    private final JournalEntryLineRepository journalLineRepository;
    private final AuditLogService auditLogService;

    public BankAccountService(BankAccountRepository bankAccountRepository,
                              ChartOfAccountRepository accountRepository,
                              JournalEntryLineRepository journalLineRepository,
                              AuditLogService auditLogService) {
        this.bankAccountRepository = bankAccountRepository;
        this.accountRepository = accountRepository;
        this.journalLineRepository = journalLineRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<BankAccountResponse> listBankAccounts(UUID organizationId, boolean activeOnly) {
        List<BankAccount> accounts = bankAccountRepository.findByOrganizationIdOrderByIsDefaultDescBankNameAsc(organizationId);
        if (activeOnly) {
            accounts = accounts.stream().filter(BankAccount::isActive).toList();
        }
        if (accounts.isEmpty()) {
            return List.of();
        }
        Set<UUID> ledgerIds = accounts.stream().map(BankAccount::getLedgerAccountId).collect(Collectors.toSet());
        Map<UUID, ChartOfAccount> coaMap = accountRepository.findAllById(ledgerIds).stream()
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));
        Map<UUID, BigDecimal> netPostedMap = new HashMap<>();
        for (Object[] row : journalLineRepository.sumPostedNetBalancesByAccountIds(organizationId, ledgerIds)) {
            netPostedMap.put((UUID) row[0], (BigDecimal) row[1]);
        }
        return accounts.stream()
                .map(b -> toResponse(b, coaMap.get(b.getLedgerAccountId()), netPostedMap.getOrDefault(b.getLedgerAccountId(), BigDecimal.ZERO)))
                .toList();
    }

    @Transactional(readOnly = true)
    public BankAccountResponse getBankAccount(UUID organizationId, UUID id) {
        BankAccount bank = bankAccountRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found in organization"));
        ChartOfAccount coa = accountRepository.findById(bank.getLedgerAccountId())
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .orElse(null);
        BigDecimal netPosted = BigDecimal.ZERO;
        for (Object[] row : journalLineRepository.sumPostedNetBalancesByAccountIds(organizationId, List.of(bank.getLedgerAccountId()))) {
            netPosted = (BigDecimal) row[1];
        }
        return toResponse(bank, coa, netPosted);
    }

    @Transactional
    public BankAccountResponse createBankAccount(UUID organizationId,
                                                 BankAccountCreateRequest request,
                                                 UUID actorUserId,
                                                 String actorEmail) {
        ChartOfAccount ledger = validateBankLedger(organizationId, request.getLedgerAccountId());
        if (bankAccountRepository.existsByOrganizationIdAndLedgerAccountId(organizationId, ledger.getId())) {
            throw new IllegalArgumentException("This Chart of Accounts ledger is already linked to another bank account");
        }
        MaskedAccount masked = maskAccountNumber(request.getAccountNumber());
        String ifsc = validateAndNormalizeIfsc(request.getIfscCode());

        if (request.isDefault()) {
            bankAccountRepository.clearDefaultForOrganization(organizationId);
        }

        BankAccount entity = new BankAccount();
        entity.setOrganizationId(organizationId);
        entity.setLedgerAccountId(ledger.getId());
        entity.setAccountHolderName(request.getAccountHolderName().trim());
        entity.setBankName(request.getBankName().trim());
        entity.setBranchName(trimToNull(request.getBranchName()));
        entity.setAccountNumberLast4(masked.last4());
        entity.setAccountNumberMasked(masked.masked());
        entity.setIfscCode(ifsc);
        entity.setAccountType(request.getAccountType() != null ? request.getAccountType() : BankAccountType.CURRENT);
        entity.setCurrency(normalizeCurrency(request.getCurrency()));
        entity.setOpeningBalance(scale(request.getOpeningBalance()));
        entity.setOpeningBalanceDate(request.getOpeningBalanceDate());
        entity.setDefault(request.isDefault());
        entity.setActive(true);
        entity.setCreatedBy(actorUserId);

        BankAccount saved = bankAccountRepository.saveAndFlush(entity);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "BANK_ACCOUNT_CREATED",
                "Created bank account " + saved.getBankName() + " (" + saved.getAccountNumberMasked() + ") -> " + ledger.getAccountCode());
        return getBankAccount(organizationId, saved.getId());
    }

    @Transactional
    public BankAccountResponse updateBankAccount(UUID organizationId,
                                                 UUID id,
                                                 BankAccountUpdateRequest request,
                                                 UUID actorUserId,
                                                 String actorEmail) {
        BankAccount entity = bankAccountRepository.findByIdAndOrganizationIdForUpdate(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found in organization"));
        ChartOfAccount ledger = validateBankLedger(organizationId, request.getLedgerAccountId());
        if (bankAccountRepository.existsByOrganizationIdAndLedgerAccountIdAndIdNot(organizationId, ledger.getId(), id)) {
            throw new IllegalArgumentException("This Chart of Accounts ledger is already linked to another bank account");
        }

        if (request.getAccountNumber() != null && !request.getAccountNumber().isBlank()) {
            MaskedAccount masked = maskAccountNumber(request.getAccountNumber());
            entity.setAccountNumberLast4(masked.last4());
            entity.setAccountNumberMasked(masked.masked());
        }
        String ifsc = validateAndNormalizeIfsc(request.getIfscCode());

        if (request.isDefault() && !entity.isDefault()) {
            bankAccountRepository.clearDefaultForOrganization(organizationId);
        }

        entity.setLedgerAccountId(ledger.getId());
        entity.setAccountHolderName(request.getAccountHolderName().trim());
        entity.setBankName(request.getBankName().trim());
        entity.setBranchName(trimToNull(request.getBranchName()));
        entity.setIfscCode(ifsc);
        entity.setAccountType(request.getAccountType() != null ? request.getAccountType() : BankAccountType.CURRENT);
        entity.setCurrency(normalizeCurrency(request.getCurrency()));
        if (request.getOpeningBalance() != null) {
            entity.setOpeningBalance(scale(request.getOpeningBalance()));
        }
        entity.setOpeningBalanceDate(request.getOpeningBalanceDate());
        entity.setDefault(request.isDefault());

        BankAccount saved = bankAccountRepository.saveAndFlush(entity);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "BANK_ACCOUNT_UPDATED",
                "Updated bank account " + saved.getBankName() + " (" + saved.getAccountNumberMasked() + ")");
        return getBankAccount(organizationId, saved.getId());
    }

    @Transactional
    public BankAccountResponse setStatus(UUID organizationId,
                                         UUID id,
                                         boolean active,
                                         UUID actorUserId,
                                         String actorEmail) {
        BankAccount entity = bankAccountRepository.findByIdAndOrganizationIdForUpdate(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found in organization"));
        entity.setActive(active);
        if (!active && entity.isDefault()) {
            entity.setDefault(false);
        }
        BankAccount saved = bankAccountRepository.saveAndFlush(entity);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "BANK_ACCOUNT_STATUS_CHANGED",
                "Set bank account " + saved.getBankName() + " (" + saved.getAccountNumberMasked() + ") active=" + active);
        return getBankAccount(organizationId, saved.getId());
    }

    @Transactional
    public BankAccountResponse setDefault(UUID organizationId,
                                          UUID id,
                                          UUID actorUserId,
                                          String actorEmail) {
        BankAccount entity = bankAccountRepository.findByIdAndOrganizationIdForUpdate(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found in organization"));
        if (!entity.isActive()) {
            throw new IllegalStateException("Inactive bank account cannot be set as default");
        }
        bankAccountRepository.clearDefaultForOrganization(organizationId);
        entity.setDefault(true);
        BankAccount saved = bankAccountRepository.saveAndFlush(entity);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "BANK_ACCOUNT_DEFAULT_SET",
                "Set default bank account " + saved.getBankName() + " (" + saved.getAccountNumberMasked() + ")");
        return getBankAccount(organizationId, saved.getId());
    }

    private ChartOfAccount validateBankLedger(UUID organizationId, UUID ledgerAccountId) {
        ChartOfAccount acc = accountRepository.findById(ledgerAccountId)
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("Ledger account not found in organization"));
        if (!acc.isActive()) {
            throw new IllegalArgumentException("Selected ledger account is inactive");
        }
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().trim().toUpperCase(Locale.ROOT) : "";
        if (acc.getAccountType() != AccountType.ASSET || !subtype.contains("BANK")) {
            throw new IllegalArgumentException("Bank account must link to an active ASSET Chart of Accounts ledger with BANK subtype");
        }
        return acc;
    }

    public static MaskedAccount maskAccountNumber(String rawNumber) {
        if (rawNumber == null) {
            throw new IllegalArgumentException("Account number is required");
        }
        String cleaned = rawNumber.replaceAll("[\\s-]+", "").trim();
        if (cleaned.length() < 4 || cleaned.length() > 32 || !cleaned.matches("^[A-Za-z0-9]+$")) {
            throw new IllegalArgumentException("Account number must be 4 to 32 alphanumeric characters");
        }
        String last4 = cleaned.substring(cleaned.length() - 4);
        int maskLen = Math.max(2, cleaned.length() - 4);
        String masked = "X".repeat(Math.min(12, maskLen)) + last4;
        return new MaskedAccount(last4, masked);
    }

    public static String validateAndNormalizeIfsc(String rawIfsc) {
        if (rawIfsc == null || rawIfsc.isBlank()) {
            return null;
        }
        String normalized = rawIfsc.trim().toUpperCase(Locale.ROOT);
        if (!normalized.matches("^[A-Z]{4}0[A-Z0-9]{6}$")) {
            throw new IllegalArgumentException("Invalid IFSC code format. Expected 11 characters (e.g., HDFC0001234)");
        }
        return normalized;
    }

    private BankAccountResponse toResponse(BankAccount b, ChartOfAccount coa, BigDecimal postedNet) {
        BigDecimal coaOpen = coa != null && coa.getOpeningBalance() != null ? coa.getOpeningBalance() : BigDecimal.ZERO;
        BigDecimal bookBal = coaOpen.add(postedNet != null ? postedNet : BigDecimal.ZERO).setScale(SCALE, RoundingMode.HALF_UP);
        return new BankAccountResponse(
                b.getId(),
                b.getOrganizationId(),
                b.getLedgerAccountId(),
                coa != null ? coa.getAccountCode() : null,
                coa != null ? coa.getAccountName() : null,
                b.getAccountHolderName(),
                b.getBankName(),
                b.getBranchName(),
                b.getAccountNumberLast4(),
                b.getAccountNumberMasked(),
                b.getIfscCode(),
                b.getAccountType(),
                b.getCurrency(),
                scale(b.getOpeningBalance()),
                b.getOpeningBalanceDate(),
                bookBal,
                b.isDefault(),
                b.isActive(),
                b.getCreatedAt(),
                b.getUpdatedAt()
        );
    }

    private static String normalizeCurrency(String c) {
        return (c != null && !c.isBlank()) ? c.trim().toUpperCase(Locale.ROOT) : "INR";
    }

    private static String trimToNull(String s) {
        return (s != null && !s.isBlank()) ? s.trim() : null;
    }

    private static BigDecimal scale(BigDecimal v) {
        return (v != null ? v : BigDecimal.ZERO).setScale(SCALE, RoundingMode.HALF_UP);
    }

    public record MaskedAccount(String last4, String masked) {}
}
