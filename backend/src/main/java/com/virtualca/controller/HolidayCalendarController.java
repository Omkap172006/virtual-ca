package com.virtualca.controller;

import com.virtualca.dto.hr.HolidayCalendarEntryRequest;
import com.virtualca.dto.hr.HolidayCalendarRequest;
import com.virtualca.dto.hr.HolidayCalendarResponse;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.HolidayCalendarService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/leave/calendars")
public class HolidayCalendarController {

    private final HolidayCalendarService calendarService;

    public HolidayCalendarController(HolidayCalendarService calendarService) {
        this.calendarService = calendarService;
    }

    @GetMapping
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<HolidayCalendarResponse>> listCalendars(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(calendarService.listCalendars(orgId));
    }

    @PostMapping
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<HolidayCalendarResponse> createCalendar(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody HolidayCalendarRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(calendarService.createCalendar(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/{calendarId}/entries")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<HolidayCalendarResponse.EntryDto> addEntry(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("calendarId") UUID calendarId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody HolidayCalendarEntryRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(calendarService.addEntry(orgId, calendarId, request, principal.getId(), principal.getEmail()));
    }

    @DeleteMapping("/entries/{entryId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Void> deleteEntry(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("entryId") UUID entryId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        calendarService.deleteEntry(orgId, entryId, principal.getId(), principal.getEmail());
        return ResponseEntity.noContent().build();
    }
}
