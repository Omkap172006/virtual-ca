package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FinancialYearClosingService {

    private static final int SCALE = 4;

    private final FinancialYearRepository fyRepository;
    private final AccountingPeriodRepository periodRepository;
    private final FinancialYearClosingRepository fyClosingRepository;
    private final ChartOfAccountRepository accountRepository;
    private final JournalEntryRepository entryRepository;
    private final JournalEntryLineRepository lineRepository;
    private final PeriodCloseChecklistService checklistService;
    private final DoubleEntryAccountingEngine doubleEntryEngine;
    private final AuditLogService auditLogService;

    public FinancialYearClosingService(FinancialYearRepository fyRepository,
                                       AccountingPeriodRepository periodRepository,
                                       FinancialYearClosingRepository fyClosingRepository,
                                       ChartOfAccountRepository accountRepository,
                                       JournalEntryRepository entryRepository,
                                       JournalEntryLineRepository lineRepository,
                                       PeriodCloseChecklistService checklistService,
                                       DoubleEntryAccountingEngine doubleEntryEngine,
                                       AuditLogService auditLogService) {
        this.fyRepository = fyRepository;
        this.periodRepository = periodRepository;
        this.fyClosingRepository = fyClosingRepository;
        this.accountRepository = accountRepository;
        this.entryRepository = entryRepository;
        this.lineRepository = lineRepository;
        this.checklistService = checklistService;
        this.doubleEntryEngine = doubleEntryEngine;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public FinancialYearClosingReadinessResponse getClosingReadiness(UUID organizationId,
                                                                     UUID financialYearId,
                                                                     UUID actorUserId,
                                                                     String actorEmail) {
        FinancialYear fy = fyRepository.findById(financialYearId)
                .filter(f -> f.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Financial year not found with id: " + financialYearId));

        List<AccountingPeriod> periods = periodRepository
                .findByOrganizationIdAndFinancialYearIdOrderByPeriodNumberAsc(organizationId, financialYearId);

        return evaluateReadinessInternal(organizationId, fy, periods, actorUserId, actorEmail);
    }

    @Transactional(readOnly = true)
    public FinancialYearClosingPreviewResponse getClosingPreview(UUID organizationId,
                                                                 UUID financialYearId,
                                                                 UUID retainedEarningsAccountId) {
        FinancialYear fy = fyRepository.findById(financialYearId)
                .filter(f -> f.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Financial year not found with id: " + financialYearId));

        ChartOfAccount reAccount = resolveAndValidateRetainedEarningsAccount(organizationId, retainedEarningsAccountId);
        return buildClosingPreview(organizationId, fy, reAccount);
    }

    @Transactional
    public FinancialYearCloseResponse closeFinancialYear(UUID organizationId,
                                                       UUID financialYearId,
                                                       FinancialYearCloseRequest request,
                                                       UUID actorUserId,
                                                       String actorEmail) {
        if (request == null || request.getRetainedEarningsAccountId() == null) {
            throw new IllegalArgumentException("Retained earnings account ID is required");
        }

        // Deterministic lock order consistent with Stage 16C:
        // financial_year -> accounting_period (ordered) -> period_close_checklist
        FinancialYear fy = fyRepository.findByIdAndOrganizationIdForUpdate(financialYearId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Financial year not found with id: " + financialYearId));

        if (fy.isClosed() || fyClosingRepository.findByOrganizationIdAndFinancialYearId(organizationId, financialYearId).isPresent()) {
            throw new IllegalStateException("Financial year '" + fy.getName() + "' is already closed");
        }

        List<AccountingPeriod> periodRefs = periodRepository
                .findByOrganizationIdAndFinancialYearIdOrderByPeriodNumberAsc(organizationId, financialYearId);
        List<AccountingPeriod> lockedPeriods = new ArrayList<>();
        for (AccountingPeriod ref : periodRefs) {
            AccountingPeriod locked = periodRepository.findByIdAndOrganizationIdForUpdate(ref.getId(), organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Accounting period not found with id: " + ref.getId()));
            lockedPeriods.add(locked);
        }

        ChartOfAccount reAccount = resolveAndValidateRetainedEarningsAccount(
                organizationId, request.getRetainedEarningsAccountId());

        FinancialYearClosingReadinessResponse readiness = evaluateReadinessInternal(
                organizationId, fy, lockedPeriods, actorUserId, actorEmail);
        if (!readiness.isReadyToClose()) {
            String failedCodes = readiness.getItems().stream()
                    .filter(i -> !"PASS".equals(i.getStatus()))
                    .map(i -> i.getCode() + " (" + i.getStatus() + ": " + i.getDetails() + ")")
                    .collect(Collectors.joining("; "));
            throw new IllegalStateException("Financial year '" + fy.getName() +
                    "' is not ready for year-end closing: " + failedCodes);
        }

        FinancialYearClosingPreviewResponse preview = buildClosingPreview(organizationId, fy, reAccount);

        UUID closingJournalId = null;
        String closingJournalNumber = null;
        boolean closingEntryPosted = false;

        if (preview.isClosingEntryRequired()) {
            AccountingPeriod finalPeriod = lockedPeriods.get(lockedPeriods.size() - 1);
            List<JournalEntryLineRequest> jeLines = preview.getJournalLines().stream()
                    .map(l -> {
                        JournalEntryLineRequest req = new JournalEntryLineRequest();
                        req.setAccountId(l.getAccountId());
                        req.setDebitAmount(l.getDebitAmount());
                        req.setCreditAmount(l.getCreditAmount());
                        req.setDescription(l.getDescription());
                        return req;
                    })
                    .collect(Collectors.toList());

            JournalEntryResponse postedJe = doubleEntryEngine.postSystemYearEndClosingEntry(
                    organizationId,
                    fy.getId(),
                    finalPeriod.getId(),
                    fy.getEndDate(),
                    "YE-CLOSE-" + fy.getName(),
                    "Year-end closing entry for " + fy.getName() +
                            " (Retained Earnings: " + reAccount.getAccountCode() + " - " + reAccount.getAccountName() + ")",
                    jeLines,
                    actorUserId,
                    actorEmail
            );

            if (postedJe.getStatus() != JournalEntryStatus.POSTED) {
                throw new IllegalStateException("Year-end closing journal entry did not post cleanly");
            }
            if (postedJe.getTotalDebit().compareTo(postedJe.getTotalCredit()) != 0
                    || postedJe.getTotalDebit().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalStateException("Year-end closing journal entry is not balanced");
            }

            closingJournalId = postedJe.getId();
            closingJournalNumber = postedJe.getEntryNumber();
            closingEntryPosted = true;
        }

        OffsetDateTime now = OffsetDateTime.now();
        fy.setClosed(true);
        fy.setClosedAt(now);
        fy.setClosedBy(actorUserId);
        fy.setRetainedEarningsAccountId(reAccount.getId());
        fy.setClosingJournalEntryId(closingJournalId);
        fyRepository.save(fy);

        FinancialYearClosing closingRecord = new FinancialYearClosing();
        closingRecord.setOrganizationId(organizationId);
        closingRecord.setFinancialYearId(fy.getId());
        closingRecord.setRetainedEarningsAccountId(reAccount.getId());
        closingRecord.setClosingJournalEntryId(closingJournalId);
        closingRecord.setTotalIncome(preview.getTotalIncome());
        closingRecord.setTotalExpense(preview.getTotalExpenses());
        closingRecord.setNetProfitOrLoss(preview.getNetProfitOrLoss());
        closingRecord.setClosingEntryPosted(closingEntryPosted);
        closingRecord.setClosedBy(actorUserId);
        closingRecord.setClosedAt(now);
        closingRecord.setNotes(request.getNotes() != null && !request.getNotes().isBlank() ? request.getNotes().trim() : null);
        fyClosingRepository.save(closingRecord);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "FINANCIAL_YEAR_CLOSED",
                "Closed financial year '" + fy.getName() + "'" +
                        (closingJournalNumber != null ? " with closing journal " + closingJournalNumber : " (zero P&L balances, no closing journal required)") +
                        ", netProfitOrLoss=" + preview.getNetProfitOrLoss() +
                        ", retainedEarningsAccount=" + reAccount.getAccountCode());

        FinancialYearCloseResponse resp = new FinancialYearCloseResponse();
        resp.setFinancialYearId(fy.getId());
        resp.setFinancialYearName(fy.getName());
        resp.setStartDate(fy.getStartDate());
        resp.setEndDate(fy.getEndDate());
        resp.setClosed(true);
        resp.setClosedAt(now);
        resp.setClosedBy(actorUserId);
        resp.setRetainedEarningsAccountId(reAccount.getId());
        resp.setRetainedEarningsAccountCode(reAccount.getAccountCode());
        resp.setRetainedEarningsAccountName(reAccount.getAccountName());
        resp.setClosingJournalEntryId(closingJournalId);
        resp.setClosingJournalEntryNumber(closingJournalNumber);
        resp.setClosingEntryPosted(closingEntryPosted);
        resp.setTotalIncome(preview.getTotalIncome());
        resp.setTotalExpense(preview.getTotalExpenses());
        resp.setNetProfitOrLoss(preview.getNetProfitOrLoss());
        resp.setNotes(closingRecord.getNotes());
        return resp;
    }

    @Transactional(readOnly = true)
    public FinancialYearCloseResponse getClosingSummary(UUID organizationId, UUID financialYearId) {
        FinancialYear fy = fyRepository.findById(financialYearId)
                .filter(f -> f.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Financial year not found with id: " + financialYearId));

        FinancialYearClosing closing = fyClosingRepository
                .findByOrganizationIdAndFinancialYearId(organizationId, financialYearId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No closing record found for financial year: " + fy.getName()));

        ChartOfAccount reAccount = accountRepository.findById(closing.getRetainedEarningsAccountId())
                .filter(a -> a.getOrganizationId().equals(organizationId))
                .orElse(null);

        String entryNumber = null;
        if (closing.getClosingJournalEntryId() != null) {
            entryNumber = entryRepository.findById(closing.getClosingJournalEntryId())
                    .filter(j -> j.getOrganizationId().equals(organizationId))
                    .map(JournalEntry::getEntryNumber)
                    .orElse(null);
        }

        FinancialYearCloseResponse resp = new FinancialYearCloseResponse();
        resp.setFinancialYearId(fy.getId());
        resp.setFinancialYearName(fy.getName());
        resp.setStartDate(fy.getStartDate());
        resp.setEndDate(fy.getEndDate());
        resp.setClosed(fy.isClosed());
        resp.setClosedAt(closing.getClosedAt());
        resp.setClosedBy(closing.getClosedBy());
        resp.setRetainedEarningsAccountId(closing.getRetainedEarningsAccountId());
        resp.setRetainedEarningsAccountCode(reAccount != null ? reAccount.getAccountCode() : null);
        resp.setRetainedEarningsAccountName(reAccount != null ? reAccount.getAccountName() : null);
        resp.setClosingJournalEntryId(closing.getClosingJournalEntryId());
        resp.setClosingJournalEntryNumber(entryNumber);
        resp.setClosingEntryPosted(closing.isClosingEntryPosted());
        resp.setTotalIncome(closing.getTotalIncome());
        resp.setTotalExpense(closing.getTotalExpense());
        resp.setNetProfitOrLoss(closing.getNetProfitOrLoss());
        resp.setNotes(closing.getNotes());
        return resp;
    }

    private FinancialYearClosingReadinessResponse evaluateReadinessInternal(UUID organizationId,
                                                                            FinancialYear fy,
                                                                            List<AccountingPeriod> periods,
                                                                            UUID actorUserId,
                                                                            String actorEmail) {
        FinancialYearClosingReadinessResponse resp = new FinancialYearClosingReadinessResponse();
        resp.setFinancialYearId(fy.getId());
        resp.setFinancialYearName(fy.getName());
        resp.setStartDate(fy.getStartDate());
        resp.setEndDate(fy.getEndDate());
        boolean alreadyClosed = fy.isClosed()
                || fyClosingRepository.findByOrganizationIdAndFinancialYearId(organizationId, fy.getId()).isPresent();
        resp.setAlreadyClosed(alreadyClosed);

        int closedCount = (int) periods.stream().filter(AccountingPeriod::isClosed).count();
        int openCount = periods.size() - closedCount;
        resp.setTotalPeriods(periods.size());
        resp.setClosedPeriods(closedCount);
        resp.setOpenPeriods(openCount);

        List<FinancialYearClosingReadinessResponse.ReadinessItem> items = new ArrayList<>();

        // 1. FY already closed
        items.add(new FinancialYearClosingReadinessResponse.ReadinessItem(
                "FY_NOT_CLOSED",
                "Financial Year Open Status",
                "BLOCKER",
                alreadyClosed ? "FAIL" : "PASS",
                alreadyClosed ? 1 : 0,
                alreadyClosed ? "Financial year is already closed." : "Financial year is open for year-end closing.",
                alreadyClosed ? "Financial year cannot be closed twice." : "None"
        ));

        // 2. FY dates valid
        boolean validDates = fy.getStartDate() != null && fy.getEndDate() != null && !fy.getStartDate().isAfter(fy.getEndDate());
        items.add(new FinancialYearClosingReadinessResponse.ReadinessItem(
                "FY_VALID_DATES",
                "Valid Financial Year Date Range",
                "BLOCKER",
                validDates ? "PASS" : "FAIL",
                validDates ? 0 : 1,
                validDates ? "Start and end dates are valid." : "Financial year start date is after end date.",
                validDates ? "None" : "Correct financial year start/end dates before closing."
        ));

        // 3. Periods exist
        boolean hasPeriods = !periods.isEmpty();
        items.add(new FinancialYearClosingReadinessResponse.ReadinessItem(
                "FY_PERIODS_EXIST",
                "Accounting Periods Configured",
                "BLOCKER",
                hasPeriods ? "PASS" : "FAIL",
                hasPeriods ? 0 : 1,
                hasPeriods ? periods.size() + " accounting period(s) configured." : "No accounting periods exist for this financial year.",
                hasPeriods ? "None" : "Create and close accounting periods for this financial year."
        ));

        // 4. All periods closed
        List<String> openPeriodNames = periods.stream()
                .filter(p -> !p.isClosed())
                .map(AccountingPeriod::getPeriodName)
                .collect(Collectors.toList());
        items.add(new FinancialYearClosingReadinessResponse.ReadinessItem(
                "FY_ALL_PERIODS_CLOSED",
                "All Accounting Periods Closed",
                "BLOCKER",
                openPeriodNames.isEmpty() ? "PASS" : "FAIL",
                openPeriodNames.size(),
                openPeriodNames.isEmpty()
                        ? "All " + periods.size() + " accounting period(s) are closed."
                        : openPeriodNames.size() + " period(s) still open: " + String.join(", ", openPeriodNames),
                openPeriodNames.isEmpty() ? "None" : "Close all open accounting periods using Stage 16C period-close controls."
        ));

        // 5. Refresh Stage 16B checklists for all periods in the FY
        int totalBlockerPeriods = 0;
        int totalUnackWarningPeriods = 0;
        List<String> blockerPeriodNames = new ArrayList<>();
        List<String> warningPeriodNames = new ArrayList<>();
        for (AccountingPeriod p : periods) {
            PeriodCloseChecklistResponse checklist = checklistService.evaluate(organizationId, p.getId(), actorUserId, actorEmail);
            if (checklist.getBlockerFailCount() > 0) {
                totalBlockerPeriods++;
                blockerPeriodNames.add(p.getPeriodName());
            }
            if (checklist.getUnacknowledgedWarningCount() > 0) {
                totalUnackWarningPeriods++;
                warningPeriodNames.add(p.getPeriodName());
            }
        }

        items.add(new FinancialYearClosingReadinessResponse.ReadinessItem(
                "FY_PERIOD_BLOCKERS",
                "Period-Close Hard Blockers",
                "BLOCKER",
                totalBlockerPeriods == 0 ? "PASS" : "FAIL",
                totalBlockerPeriods,
                totalBlockerPeriods == 0
                        ? "No unresolved hard blockers across any period."
                        : totalBlockerPeriods + " period(s) have unresolved hard blockers: " + String.join(", ", blockerPeriodNames),
                totalBlockerPeriods == 0 ? "None" : "Resolve draft vouchers, draft journal entries, unfinalized payroll, or pending depreciation in the listed period(s)."
        ));

        items.add(new FinancialYearClosingReadinessResponse.ReadinessItem(
                "FY_PERIOD_WARNINGS",
                "Period-Close Warning Acknowledgements",
                "WARNING",
                totalUnackWarningPeriods == 0 ? "PASS" : "WARNING",
                totalUnackWarningPeriods,
                totalUnackWarningPeriods == 0
                        ? "All period-close warnings are resolved or acknowledged."
                        : totalUnackWarningPeriods + " period(s) have unacknowledged warnings: " + String.join(", ", warningPeriodNames),
                totalUnackWarningPeriods == 0 ? "None" : "Acknowledge or resolve remaining warnings in the Period Close Checklist."
        ));

        // Equity accounts for retained earnings selection
        List<ChartOfAccount> equityAccounts = accountRepository
                .findByOrganizationIdAndAccountTypeOrderByAccountCodeAsc(organizationId, AccountType.EQUITY)
                .stream()
                .filter(ChartOfAccount::isActive)
                .collect(Collectors.toList());

        List<FinancialYearClosingReadinessResponse.EquityAccountOption> equityOptions = equityAccounts.stream()
                .map(a -> new FinancialYearClosingReadinessResponse.EquityAccountOption(
                        a.getId(), a.getAccountCode(), a.getAccountName(), a.getAccountSubtype()))
                .collect(Collectors.toList());
        resp.setEligibleEquityAccounts(equityOptions);

        UUID suggestedId = findSuggestedRetainedEarningsAccountId(equityAccounts);
        resp.setSuggestedRetainedEarningsAccountId(suggestedId);

        boolean hasEquityAccount = !equityAccounts.isEmpty();
        items.add(new FinancialYearClosingReadinessResponse.ReadinessItem(
                "FY_RETAINED_EARNINGS_ACCOUNT",
                "Eligible Equity / Retained Earnings Account",
                "BLOCKER",
                hasEquityAccount ? "PASS" : "FAIL",
                hasEquityAccount ? 0 : 1,
                hasEquityAccount
                        ? equityAccounts.size() + " active equity account(s) available."
                        : "No active EQUITY account exists in the organization's Chart of Accounts.",
                hasEquityAccount ? "None" : "Create an active EQUITY account (e.g. Retained Earnings) in Chart of Accounts."
        ));

        int blockers = (int) items.stream()
                .filter(i -> "BLOCKER".equals(i.getSeverity()) && !"PASS".equals(i.getStatus()))
                .count();
        int warnings = (int) items.stream()
                .filter(i -> "WARNING".equals(i.getSeverity()) && !"PASS".equals(i.getStatus()))
                .count();

        resp.setBlockerCount(blockers);
        resp.setWarningCount(warnings);
        resp.setReadyToClose(blockers == 0 && warnings == 0);
        resp.setItems(items);
        return resp;
    }

    private ChartOfAccount resolveAndValidateRetainedEarningsAccount(UUID organizationId, UUID accountId) {
        if (accountId == null) {
            List<ChartOfAccount> equityAccounts = accountRepository
                    .findByOrganizationIdAndAccountTypeOrderByAccountCodeAsc(organizationId, AccountType.EQUITY)
                    .stream()
                    .filter(ChartOfAccount::isActive)
                    .collect(Collectors.toList());
            UUID suggestedId = findSuggestedRetainedEarningsAccountId(equityAccounts);
            if (suggestedId == null) {
                throw new IllegalArgumentException(
                        "Retained earnings account selection is required because no unique Retained Earnings equity account could be identified.");
            }
            return equityAccounts.stream()
                    .filter(a -> a.getId().equals(suggestedId))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Retained earnings account not found"));
        }

        ChartOfAccount account = accountRepository.findById(accountId)
                .filter(a -> a.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new IllegalArgumentException(
                        "Retained earnings account not found in this organization"));

        if (!account.isActive()) {
            throw new IllegalArgumentException(
                    "Selected retained earnings account '" + account.getAccountCode() + "' is inactive");
        }
        if (account.getAccountType() != AccountType.EQUITY) {
            throw new IllegalArgumentException(
                    "Selected retained earnings account '" + account.getAccountCode() + " - " + account.getAccountName() +
                            "' must be an EQUITY account, not " + account.getAccountType());
        }
        return account;
    }

    private UUID findSuggestedRetainedEarningsAccountId(List<ChartOfAccount> activeEquityAccounts) {
        List<ChartOfAccount> matches = activeEquityAccounts.stream()
                .filter(a -> (a.getAccountName() != null && a.getAccountName().toLowerCase().contains("retained earnings"))
                        || (a.getAccountSubtype() != null && a.getAccountSubtype().toLowerCase().contains("retained")))
                .collect(Collectors.toList());
        return matches.size() == 1 ? matches.get(0).getId() : null;
    }

    private FinancialYearClosingPreviewResponse buildClosingPreview(UUID organizationId,
                                                                      FinancialYear fy,
                                                                      ChartOfAccount reAccount) {
        List<ChartOfAccount> allAccounts = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId);
        Map<UUID, ChartOfAccount> accountById = allAccounts.stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));

        List<Object[]> rows = fy.getClosingJournalEntryId() != null
                ? lineRepository.summarizePostedDebitsAndCreditsByAccountBetweenExcluding(
                        organizationId, fy.getStartDate(), fy.getEndDate(), fy.getClosingJournalEntryId())
                : lineRepository.summarizePostedDebitsAndCreditsByAccountBetween(
                        organizationId, fy.getStartDate(), fy.getEndDate());

        Map<UUID, BigDecimal[]> totalsByAccount = new HashMap<>();
        for (Object[] row : rows) {
            UUID accId = (UUID) row[0];
            BigDecimal debit = row[1] != null ? ((BigDecimal) row[1]).setScale(SCALE, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
            BigDecimal credit = row[2] != null ? ((BigDecimal) row[2]).setScale(SCALE, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
            totalsByAccount.put(accId, new BigDecimal[]{debit, credit});
        }

        List<FinancialYearClosingPreviewResponse.AccountBalanceItem> incomeItems = new ArrayList<>();
        List<FinancialYearClosingPreviewResponse.AccountBalanceItem> expenseItems = new ArrayList<>();
        List<FinancialYearClosingPreviewResponse.ClosingJournalLinePreview> journalLines = new ArrayList<>();

        BigDecimal totalIncome = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal totalExpenses = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal totalClosingDebit = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal totalClosingCredit = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);

        for (ChartOfAccount acc : allAccounts) {
            AccountType type = acc.getAccountType();
            if (type == null || (!type.isIncome() && type != AccountType.EXPENSE)) {
                continue; // Exclude ASSET, LIABILITY, EQUITY balance-sheet accounts
            }
            BigDecimal[] sums = totalsByAccount.get(acc.getId());
            if (sums == null) {
                continue;
            }
            BigDecimal debit = sums[0];
            BigDecimal credit = sums[1];
            if (debit.compareTo(credit) == 0) {
                continue; // Already zero net balance for the financial year
            }

            if (type.isIncome()) {
                BigDecimal netCredit = credit.subtract(debit).setScale(SCALE, RoundingMode.HALF_UP);
                totalIncome = totalIncome.add(netCredit);
                incomeItems.add(new FinancialYearClosingPreviewResponse.AccountBalanceItem(
                        acc.getId(), acc.getAccountCode(), acc.getAccountName(), type.name(),
                        debit, credit, netCredit));

                if (netCredit.compareTo(BigDecimal.ZERO) > 0) {
                    journalLines.add(new FinancialYearClosingPreviewResponse.ClosingJournalLinePreview(
                            acc.getId(), acc.getAccountCode(), acc.getAccountName(),
                            netCredit, BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP),
                            "Close income account " + acc.getAccountCode() + " - " + acc.getAccountName()));
                    totalClosingDebit = totalClosingDebit.add(netCredit);
                } else {
                    BigDecimal absVal = netCredit.abs();
                    journalLines.add(new FinancialYearClosingPreviewResponse.ClosingJournalLinePreview(
                            acc.getId(), acc.getAccountCode(), acc.getAccountName(),
                            BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP), absVal,
                            "Close contra/debit income account " + acc.getAccountCode() + " - " + acc.getAccountName()));
                    totalClosingCredit = totalClosingCredit.add(absVal);
                }
            } else {
                BigDecimal netDebit = debit.subtract(credit).setScale(SCALE, RoundingMode.HALF_UP);
                totalExpenses = totalExpenses.add(netDebit);
                expenseItems.add(new FinancialYearClosingPreviewResponse.AccountBalanceItem(
                        acc.getId(), acc.getAccountCode(), acc.getAccountName(), type.name(),
                        debit, credit, netDebit));

                if (netDebit.compareTo(BigDecimal.ZERO) > 0) {
                    journalLines.add(new FinancialYearClosingPreviewResponse.ClosingJournalLinePreview(
                            acc.getId(), acc.getAccountCode(), acc.getAccountName(),
                            BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP), netDebit,
                            "Close expense account " + acc.getAccountCode() + " - " + acc.getAccountName()));
                    totalClosingCredit = totalClosingCredit.add(netDebit);
                } else {
                    BigDecimal absVal = netDebit.abs();
                    journalLines.add(new FinancialYearClosingPreviewResponse.ClosingJournalLinePreview(
                            acc.getId(), acc.getAccountCode(), acc.getAccountName(),
                            absVal, BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP),
                            "Close credit-balance expense account " + acc.getAccountCode() + " - " + acc.getAccountName()));
                    totalClosingDebit = totalClosingDebit.add(absVal);
                }
            }
        }

        BigDecimal netProfitOrLoss = totalIncome.subtract(totalExpenses).setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal transferAmount = netProfitOrLoss.abs().setScale(SCALE, RoundingMode.HALF_UP);
        String direction = "NONE";

        if (netProfitOrLoss.compareTo(BigDecimal.ZERO) > 0) {
            direction = "CREDIT";
            journalLines.add(new FinancialYearClosingPreviewResponse.ClosingJournalLinePreview(
                    reAccount.getId(), reAccount.getAccountCode(), reAccount.getAccountName(),
                    BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP), transferAmount,
                    "Transfer net profit for " + fy.getName() + " to Retained Earnings"));
            totalClosingCredit = totalClosingCredit.add(transferAmount);
        } else if (netProfitOrLoss.compareTo(BigDecimal.ZERO) < 0) {
            direction = "DEBIT";
            journalLines.add(new FinancialYearClosingPreviewResponse.ClosingJournalLinePreview(
                    reAccount.getId(), reAccount.getAccountCode(), reAccount.getAccountName(),
                    transferAmount, BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP),
                    "Transfer net loss for " + fy.getName() + " to Retained Earnings"));
            totalClosingDebit = totalClosingDebit.add(transferAmount);
        }

        boolean closingEntryRequired = !journalLines.isEmpty();
        boolean balanced = totalClosingDebit.compareTo(totalClosingCredit) == 0;

        FinancialYearClosingPreviewResponse preview = new FinancialYearClosingPreviewResponse();
        preview.setFinancialYearId(fy.getId());
        preview.setFinancialYearName(fy.getName());
        preview.setStartDate(fy.getStartDate());
        preview.setEndDate(fy.getEndDate());
        preview.setRetainedEarningsAccountId(reAccount.getId());
        preview.setRetainedEarningsAccountCode(reAccount.getAccountCode());
        preview.setRetainedEarningsAccountName(reAccount.getAccountName());
        preview.setTotalIncome(totalIncome);
        preview.setTotalExpenses(totalExpenses);
        preview.setNetProfitOrLoss(netProfitOrLoss);
        preview.setRetainedEarningsTransferAmount(transferAmount);
        preview.setTransferDirection(direction);
        preview.setClosingEntryRequired(closingEntryRequired);
        preview.setTotalClosingDebit(totalClosingDebit);
        preview.setTotalClosingCredit(totalClosingCredit);
        preview.setBalanced(balanced);
        preview.setIncomeAccounts(incomeItems);
        preview.setExpenseAccounts(expenseItems);
        preview.setJournalLines(journalLines);
        return preview;
    }
}
