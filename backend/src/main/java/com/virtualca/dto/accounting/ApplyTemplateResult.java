package com.virtualca.dto.accounting;

public class ApplyTemplateResult {
    private String templateId;
    private String templateName;
    private int accountsAdded;
    private int accountsSkipped;
    private int totalAccounts;
    private String message;

    public ApplyTemplateResult() {}

    public ApplyTemplateResult(String templateId, String templateName, int accountsAdded,
                               int accountsSkipped, int totalAccounts, String message) {
        this.templateId = templateId;
        this.templateName = templateName;
        this.accountsAdded = accountsAdded;
        this.accountsSkipped = accountsSkipped;
        this.totalAccounts = totalAccounts;
        this.message = message;
    }

    public String getTemplateId() { return templateId; }
    public void setTemplateId(String templateId) { this.templateId = templateId; }
    public String getTemplateName() { return templateName; }
    public void setTemplateName(String templateName) { this.templateName = templateName; }
    public int getAccountsAdded() { return accountsAdded; }
    public void setAccountsAdded(int accountsAdded) { this.accountsAdded = accountsAdded; }
    public int getAccountsSkipped() { return accountsSkipped; }
    public void setAccountsSkipped(int accountsSkipped) { this.accountsSkipped = accountsSkipped; }
    public int getTotalAccounts() { return totalAccounts; }
    public void setTotalAccounts(int totalAccounts) { this.totalAccounts = totalAccounts; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}

