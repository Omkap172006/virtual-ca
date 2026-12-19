package com.virtualca.dto.accounting;

import com.virtualca.model.accounting.PeriodCloseChecklistStatus;
import com.virtualca.model.accounting.PeriodCloseItemStatus;
import com.virtualca.model.accounting.PeriodCloseSeverity;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class PeriodCloseChecklistResponse {

    private UUID id;
    private UUID organizationId;
    private UUID financialYearId;
    private UUID accountingPeriodId;
    private String periodName;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean periodClosed;
    private PeriodCloseChecklistStatus status;
    private int blockerFailCount;
    private int unacknowledgedWarningCount;
    private int acknowledgedWarningCount;
    private int passCount;
    private int infoCount;
    private OffsetDateTime generatedAt;
    private OffsetDateTime lastEvaluatedAt;
    private UUID generatedBy;
    private List<ItemDto> items;

    public static class ItemDto {
        private UUID id;
        private String checkCode;
        private String title;
        private String description;
        private String category;
        private PeriodCloseSeverity severity;
        private PeriodCloseItemStatus status;
        private int affectedRecordCount;
        private String evaluationDetails;
        private OffsetDateTime evaluatedAt;
        private UUID acknowledgedBy;
        private OffsetDateTime acknowledgedAt;
        private String acknowledgementReason;

        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }
        public String getCheckCode() { return checkCode; }
        public void setCheckCode(String checkCode) { this.checkCode = checkCode; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public PeriodCloseSeverity getSeverity() { return severity; }
        public void setSeverity(PeriodCloseSeverity severity) { this.severity = severity; }
        public PeriodCloseItemStatus getStatus() { return status; }
        public void setStatus(PeriodCloseItemStatus status) { this.status = status; }
        public int getAffectedRecordCount() { return affectedRecordCount; }
        public void setAffectedRecordCount(int affectedRecordCount) { this.affectedRecordCount = affectedRecordCount; }
        public String getEvaluationDetails() { return evaluationDetails; }
        public void setEvaluationDetails(String evaluationDetails) { this.evaluationDetails = evaluationDetails; }
        public OffsetDateTime getEvaluatedAt() { return evaluatedAt; }
        public void setEvaluatedAt(OffsetDateTime evaluatedAt) { this.evaluatedAt = evaluatedAt; }
        public UUID getAcknowledgedBy() { return acknowledgedBy; }
        public void setAcknowledgedBy(UUID acknowledgedBy) { this.acknowledgedBy = acknowledgedBy; }
        public OffsetDateTime getAcknowledgedAt() { return acknowledgedAt; }
        public void setAcknowledgedAt(OffsetDateTime acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
        public String getAcknowledgementReason() { return acknowledgementReason; }
        public void setAcknowledgementReason(String acknowledgementReason) { this.acknowledgementReason = acknowledgementReason; }
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
    public String getPeriodName() { return periodName; }
    public void setPeriodName(String periodName) { this.periodName = periodName; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public boolean isPeriodClosed() { return periodClosed; }
    public void setPeriodClosed(boolean periodClosed) { this.periodClosed = periodClosed; }
    public PeriodCloseChecklistStatus getStatus() { return status; }
    public void setStatus(PeriodCloseChecklistStatus status) { this.status = status; }
    public int getBlockerFailCount() { return blockerFailCount; }
    public void setBlockerFailCount(int blockerFailCount) { this.blockerFailCount = blockerFailCount; }
    public int getUnacknowledgedWarningCount() { return unacknowledgedWarningCount; }
    public void setUnacknowledgedWarningCount(int unacknowledgedWarningCount) { this.unacknowledgedWarningCount = unacknowledgedWarningCount; }
    public int getAcknowledgedWarningCount() { return acknowledgedWarningCount; }
    public void setAcknowledgedWarningCount(int acknowledgedWarningCount) { this.acknowledgedWarningCount = acknowledgedWarningCount; }
    public int getPassCount() { return passCount; }
    public void setPassCount(int passCount) { this.passCount = passCount; }
    public int getInfoCount() { return infoCount; }
    public void setInfoCount(int infoCount) { this.infoCount = infoCount; }
    public OffsetDateTime getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(OffsetDateTime generatedAt) { this.generatedAt = generatedAt; }
    public OffsetDateTime getLastEvaluatedAt() { return lastEvaluatedAt; }
    public void setLastEvaluatedAt(OffsetDateTime lastEvaluatedAt) { this.lastEvaluatedAt = lastEvaluatedAt; }
    public UUID getGeneratedBy() { return generatedBy; }
    public void setGeneratedBy(UUID generatedBy) { this.generatedBy = generatedBy; }
    public List<ItemDto> getItems() { return items; }
    public void setItems(List<ItemDto> items) { this.items = items; }
}
