package com.virtualca.dto.hr;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class WorkShiftResponse {

    private UUID id;
    private UUID organizationId;
    private String code;
    private String name;
    private String description;
    private LocalTime startTime;
    private LocalTime endTime;
    private boolean overnight;
    private String timezone;
    private int gracePeriodMinutes;
    private int earlyDepartureThresholdMinutes;
    private int fullDayMinMinutes;
    private int halfDayMinMinutes;
    private List<DayOfWeek> weeklyOffDays;
    private boolean active;
    private long version;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    public boolean isOvernight() { return overnight; }
    public void setOvernight(boolean overnight) { this.overnight = overnight; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public int getGracePeriodMinutes() { return gracePeriodMinutes; }
    public void setGracePeriodMinutes(int gracePeriodMinutes) { this.gracePeriodMinutes = gracePeriodMinutes; }
    public int getEarlyDepartureThresholdMinutes() { return earlyDepartureThresholdMinutes; }
    public void setEarlyDepartureThresholdMinutes(int earlyDepartureThresholdMinutes) { this.earlyDepartureThresholdMinutes = earlyDepartureThresholdMinutes; }
    public int getFullDayMinMinutes() { return fullDayMinMinutes; }
    public void setFullDayMinMinutes(int fullDayMinMinutes) { this.fullDayMinMinutes = fullDayMinMinutes; }
    public int getHalfDayMinMinutes() { return halfDayMinMinutes; }
    public void setHalfDayMinMinutes(int halfDayMinMinutes) { this.halfDayMinMinutes = halfDayMinMinutes; }
    public List<DayOfWeek> getWeeklyOffDays() { return weeklyOffDays; }
    public void setWeeklyOffDays(List<DayOfWeek> weeklyOffDays) { this.weeklyOffDays = weeklyOffDays; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
