package com.virtualca.dto.hr;

import java.util.UUID;

public class AttendanceSummaryResponse {

    private UUID employeeId;
    private String employeeCode;
    private String employeeName;
    private UUID departmentId;
    private String departmentName;
    private int year;
    private int month;
    private int presentDays;
    private int absentDays;
    private int halfDays;
    private int paidLeaveDays;
    private int unpaidLeaveDays;
    private int holidayDays;
    private int weeklyOffDays;
    private int totalRecordedDays;
    private int totalWorkedMinutes;
    private int totalLateMinutes;
    private int totalEarlyDepartureMinutes;

    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public UUID getDepartmentId() { return departmentId; }
    public void setDepartmentId(UUID departmentId) { this.departmentId = departmentId; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }
    public int getMonth() { return month; }
    public void setMonth(int month) { this.month = month; }
    public int getPresentDays() { return presentDays; }
    public void setPresentDays(int presentDays) { this.presentDays = presentDays; }
    public int getAbsentDays() { return absentDays; }
    public void setAbsentDays(int absentDays) { this.absentDays = absentDays; }
    public int getHalfDays() { return halfDays; }
    public void setHalfDays(int halfDays) { this.halfDays = halfDays; }
    public int getPaidLeaveDays() { return paidLeaveDays; }
    public void setPaidLeaveDays(int paidLeaveDays) { this.paidLeaveDays = paidLeaveDays; }
    public int getUnpaidLeaveDays() { return unpaidLeaveDays; }
    public void setUnpaidLeaveDays(int unpaidLeaveDays) { this.unpaidLeaveDays = unpaidLeaveDays; }
    public int getHolidayDays() { return holidayDays; }
    public void setHolidayDays(int holidayDays) { this.holidayDays = holidayDays; }
    public int getWeeklyOffDays() { return weeklyOffDays; }
    public void setWeeklyOffDays(int weeklyOffDays) { this.weeklyOffDays = weeklyOffDays; }
    public int getTotalRecordedDays() { return totalRecordedDays; }
    public void setTotalRecordedDays(int totalRecordedDays) { this.totalRecordedDays = totalRecordedDays; }
    public int getTotalWorkedMinutes() { return totalWorkedMinutes; }
    public void setTotalWorkedMinutes(int totalWorkedMinutes) { this.totalWorkedMinutes = totalWorkedMinutes; }
    public int getTotalLateMinutes() { return totalLateMinutes; }
    public void setTotalLateMinutes(int totalLateMinutes) { this.totalLateMinutes = totalLateMinutes; }
    public int getTotalEarlyDepartureMinutes() { return totalEarlyDepartureMinutes; }
    public void setTotalEarlyDepartureMinutes(int totalEarlyDepartureMinutes) { this.totalEarlyDepartureMinutes = totalEarlyDepartureMinutes; }
}
