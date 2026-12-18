package com.virtualca.dto.hr;

import jakarta.validation.constraints.*;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

public class WorkShiftRequest {

    @NotBlank(message = "Shift code is required")
    @Size(max = 50, message = "Shift code must be at most 50 characters")
    private String code;

    @NotBlank(message = "Shift name is required")
    @Size(max = 150, message = "Shift name must be at most 150 characters")
    private String name;

    @Size(max = 500, message = "Description must be at most 500 characters")
    private String description;

    @NotNull(message = "Start time is required")
    private LocalTime startTime;

    @NotNull(message = "End time is required")
    private LocalTime endTime;

    private boolean overnight = false;

    @NotBlank(message = "Timezone is required (e.g. Asia/Kolkata)")
    @Size(max = 64, message = "Timezone must be at most 64 characters")
    private String timezone;

    @Min(value = 0, message = "Grace period minutes cannot be negative")
    @Max(value = 240, message = "Grace period minutes must be at most 240")
    private int gracePeriodMinutes = 0;

    @Min(value = 0, message = "Early departure threshold cannot be negative")
    @Max(value = 240, message = "Early departure threshold must be at most 240")
    private int earlyDepartureThresholdMinutes = 0;

    @Min(value = 1, message = "Full-day minimum minutes must be at least 1")
    @Max(value = 1440, message = "Full-day minimum minutes must be at most 1440")
    private int fullDayMinMinutes = 480;

    @Min(value = 1, message = "Half-day minimum minutes must be at least 1")
    @Max(value = 1440, message = "Half-day minimum minutes must be at most 1440")
    private int halfDayMinMinutes = 240;

    private List<DayOfWeek> weeklyOffDays = List.of();

    private boolean active = true;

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
}
