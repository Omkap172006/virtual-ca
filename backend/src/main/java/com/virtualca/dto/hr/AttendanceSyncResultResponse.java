package com.virtualca.dto.hr;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class AttendanceSyncResultResponse {

    private LocalDate startDate;
    private LocalDate endDate;
    private int createdCount;
    private int updatedCount;
    private int removedStaleCount;
    private int skippedManualConflictCount;
    private int skippedPartialLeaveCount;
    private List<SyncMessage> messages = new ArrayList<>();

    public static class SyncMessage {
        private UUID employeeId;
        private LocalDate date;
        private String code;
        private String detail;

        public SyncMessage() {}
        public SyncMessage(UUID employeeId, LocalDate date, String code, String detail) {
            this.employeeId = employeeId;
            this.date = date;
            this.code = code;
            this.detail = detail;
        }

        public UUID getEmployeeId() { return employeeId; }
        public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
        public LocalDate getDate() { return date; }
        public void setDate(LocalDate date) { this.date = date; }
        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public String getDetail() { return detail; }
        public void setDetail(String detail) { this.detail = detail; }
    }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public int getCreatedCount() { return createdCount; }
    public void setCreatedCount(int createdCount) { this.createdCount = createdCount; }
    public int getUpdatedCount() { return updatedCount; }
    public void setUpdatedCount(int updatedCount) { this.updatedCount = updatedCount; }
    public int getRemovedStaleCount() { return removedStaleCount; }
    public void setRemovedStaleCount(int removedStaleCount) { this.removedStaleCount = removedStaleCount; }
    public int getSkippedManualConflictCount() { return skippedManualConflictCount; }
    public void setSkippedManualConflictCount(int skippedManualConflictCount) { this.skippedManualConflictCount = skippedManualConflictCount; }
    public int getSkippedPartialLeaveCount() { return skippedPartialLeaveCount; }
    public void setSkippedPartialLeaveCount(int skippedPartialLeaveCount) { this.skippedPartialLeaveCount = skippedPartialLeaveCount; }
    public List<SyncMessage> getMessages() { return messages; }
    public void setMessages(List<SyncMessage> messages) { this.messages = messages; }
}
