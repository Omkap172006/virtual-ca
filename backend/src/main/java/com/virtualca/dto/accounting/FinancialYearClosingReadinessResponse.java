package com.virtualca.dto.accounting;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class FinancialYearClosingReadinessResponse {

    private UUID financialYearId;
    private String financialYearName;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean alreadyClosed;
    private boolean readyToClose;
    private int totalPeriods;
    private int closedPeriods;
    private int openPeriods;
    private int blockerCount;
    private int warningCount;
    private UUID suggestedRetainedEarningsAccountId;
    private List<EquityAccountOption> eligibleEquityAccounts = new ArrayList<>();
    private List<ReadinessItem> items = new ArrayList<>();

    public static class EquityAccountOption {
        private UUID id;
        private String accountCode;
        private String accountName;
        private String accountSubtype;

        public EquityAccountOption() {}

        public EquityAccountOption(UUID id, String accountCode, String accountName, String accountSubtype) {
            this.id = id;
            this.accountCode = accountCode;
            this.accountName = accountName;
            this.accountSubtype = accountSubtype;
        }

        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }
        public String getAccountCode() { return accountCode; }
        public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
        public String getAccountName() { return accountName; }
        public void setAccountName(String accountName) { this.accountName = accountName; }
        public String getAccountSubtype() { return accountSubtype; }
        public void setAccountSubtype(String accountSubtype) { this.accountSubtype = accountSubtype; }
    }

    public static class ReadinessItem {
        private String code;
        private String title;
        private String severity; // BLOCKER or WARNING
        private String status;   // PASS, FAIL, WARNING
        private int affectedCount;
        private String details;
        private String correctiveAction;

        public ReadinessItem() {}

        public ReadinessItem(String code, String title, String severity, String status,
                             int affectedCount, String details, String correctiveAction) {
            this.code = code;
            this.title = title;
            this.severity = severity;
            this.status = status;
            this.affectedCount = affectedCount;
            this.details = details;
            this.correctiveAction = correctiveAction;
        }

        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getSeverity() { return severity; }
        public void setSeverity(String severity) { this.severity = severity; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public int getAffectedCount() { return affectedCount; }
        public void setAffectedCount(int affectedCount) { this.affectedCount = affectedCount; }
        public String getDetails() { return details; }
        public void setDetails(String details) { this.details = details; }
        public String getCorrectiveAction() { return correctiveAction; }
        public void setCorrectiveAction(String correctiveAction) { this.correctiveAction = correctiveAction; }
    }

    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public String getFinancialYearName() { return financialYearName; }
    public void setFinancialYearName(String financialYearName) { this.financialYearName = financialYearName; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public boolean isAlreadyClosed() { return alreadyClosed; }
    public void setAlreadyClosed(boolean alreadyClosed) { this.alreadyClosed = alreadyClosed; }
    public boolean isReadyToClose() { return readyToClose; }
    public void setReadyToClose(boolean readyToClose) { this.readyToClose = readyToClose; }
    public int getTotalPeriods() { return totalPeriods; }
    public void setTotalPeriods(int totalPeriods) { this.totalPeriods = totalPeriods; }
    public int getClosedPeriods() { return closedPeriods; }
    public void setClosedPeriods(int closedPeriods) { this.closedPeriods = closedPeriods; }
    public int getOpenPeriods() { return openPeriods; }
    public void setOpenPeriods(int openPeriods) { this.openPeriods = openPeriods; }
    public int getBlockerCount() { return blockerCount; }
    public void setBlockerCount(int blockerCount) { this.blockerCount = blockerCount; }
    public int getWarningCount() { return warningCount; }
    public void setWarningCount(int warningCount) { this.warningCount = warningCount; }
    public UUID getSuggestedRetainedEarningsAccountId() { return suggestedRetainedEarningsAccountId; }
    public void setSuggestedRetainedEarningsAccountId(UUID suggestedRetainedEarningsAccountId) { this.suggestedRetainedEarningsAccountId = suggestedRetainedEarningsAccountId; }
    public List<EquityAccountOption> getEligibleEquityAccounts() { return eligibleEquityAccounts; }
    public void setEligibleEquityAccounts(List<EquityAccountOption> eligibleEquityAccounts) { this.eligibleEquityAccounts = eligibleEquityAccounts; }
    public List<ReadinessItem> getItems() { return items; }
    public void setItems(List<ReadinessItem> items) { this.items = items; }
}
