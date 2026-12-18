package com.virtualca.dto.hr;

import com.virtualca.model.hr.TaxRegime;
import com.virtualca.model.hr.TaxRegimeSelectionStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

public class EmployeeTaxRegimeSelectionResponse {

    private UUID id;
    private UUID organizationId;
    private UUID employeeId;
    private String employeeCode;
    private String employeeName;
    private String financialYear;
    private TaxRegime regime;
    private TaxRegimeSelectionStatus status;
    private UUID submittedBy;
    private OffsetDateTime selectedAt;
    private String notes;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public String getFinancialYear() { return financialYear; }
    public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
    public TaxRegime getRegime() { return regime; }
    public void setRegime(TaxRegime regime) { this.regime = regime; }
    public TaxRegimeSelectionStatus getStatus() { return status; }
    public void setStatus(TaxRegimeSelectionStatus status) { this.status = status; }
    public UUID getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(UUID submittedBy) { this.submittedBy = submittedBy; }
    public OffsetDateTime getSelectedAt() { return selectedAt; }
    public void setSelectedAt(OffsetDateTime selectedAt) { this.selectedAt = selectedAt; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
