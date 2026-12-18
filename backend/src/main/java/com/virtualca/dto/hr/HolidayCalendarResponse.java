package com.virtualca.dto.hr;

import com.virtualca.model.hr.HolidayType;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class HolidayCalendarResponse {

    private UUID id;
    private UUID organizationId;
    private String code;
    private String name;
    private String description;
    private String location;
    private UUID departmentId;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private boolean active;
    private List<EntryDto> entries;

    public static class EntryDto {
        private UUID id;
        private LocalDate holidayDate;
        private String holidayName;
        private HolidayType holidayType;
        private String description;

        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }
        public LocalDate getHolidayDate() { return holidayDate; }
        public void setHolidayDate(LocalDate holidayDate) { this.holidayDate = holidayDate; }
        public String getHolidayName() { return holidayName; }
        public void setHolidayName(String holidayName) { this.holidayName = holidayName; }
        public HolidayType getHolidayType() { return holidayType; }
        public void setHolidayType(HolidayType holidayType) { this.holidayType = holidayType; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }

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
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public UUID getDepartmentId() { return departmentId; }
    public void setDepartmentId(UUID departmentId) { this.departmentId = departmentId; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public List<EntryDto> getEntries() { return entries; }
    public void setEntries(List<EntryDto> entries) { this.entries = entries; }
}
