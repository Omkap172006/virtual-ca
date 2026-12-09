package com.virtualca.dto.accounting.banking;

public class BankCsvColumnMapping {

    private String dateColumn = "Date";
    private String descriptionColumn = "Description";
    private String debitColumn = "Debit";
    private String creditColumn = "Credit";
    private String signedAmountColumn;
    private String referenceColumn = "Reference";
    private String valueDateColumn = "Value Date";
    private String balanceColumn = "Balance";
    private String dateFormat;
    private boolean useSignedAmount = false;

    public String getDateColumn() { return dateColumn; }
    public void setDateColumn(String dateColumn) { this.dateColumn = dateColumn; }
    public String getDescriptionColumn() { return descriptionColumn; }
    public void setDescriptionColumn(String descriptionColumn) { this.descriptionColumn = descriptionColumn; }
    public String getDebitColumn() { return debitColumn; }
    public void setDebitColumn(String debitColumn) { this.debitColumn = debitColumn; }
    public String getCreditColumn() { return creditColumn; }
    public void setCreditColumn(String creditColumn) { this.creditColumn = creditColumn; }
    public String getSignedAmountColumn() { return signedAmountColumn; }
    public void setSignedAmountColumn(String signedAmountColumn) { this.signedAmountColumn = signedAmountColumn; }
    public String getReferenceColumn() { return referenceColumn; }
    public void setReferenceColumn(String referenceColumn) { this.referenceColumn = referenceColumn; }
    public String getValueDateColumn() { return valueDateColumn; }
    public void setValueDateColumn(String valueDateColumn) { this.valueDateColumn = valueDateColumn; }
    public String getBalanceColumn() { return balanceColumn; }
    public void setBalanceColumn(String balanceColumn) { this.balanceColumn = balanceColumn; }
    public String getDateFormat() { return dateFormat; }
    public void setDateFormat(String dateFormat) { this.dateFormat = dateFormat; }
    public boolean isUseSignedAmount() { return useSignedAmount; }
    public void setUseSignedAmount(boolean useSignedAmount) { this.useSignedAmount = useSignedAmount; }
}
