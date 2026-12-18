package com.virtualca.dto.hr;

import com.virtualca.model.hr.HolidayType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class HolidayCalendarEntryRequest {

    @NotNull
    private LocalDate holidayDate;

    @NotBlank @Size(max = 150)
    private String holidayName;

    @NotNull
    private HolidayType holidayType = HolidayType.PUBLIC;

    @Size(max = 500)
    private String description;

    public LocalDate getHolidayDate() { return holidayDate; }
    public void setHolidayDate(LocalDate holidayDate) { this.holidayDate = holidayDate; }
    public String getHolidayName() { return holidayName; }
    public void setHolidayName(String holidayName) { this.holidayName = holidayName; }
    public HolidayType getHolidayType() { return holidayType; }
    public void setHolidayType(HolidayType holidayType) { this.holidayType = holidayType; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
