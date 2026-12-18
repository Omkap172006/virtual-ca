package com.virtualca.repository.hr;

import com.virtualca.model.hr.HolidayCalendarEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HolidayCalendarEntryRepository extends JpaRepository<HolidayCalendarEntry, UUID> {

    List<HolidayCalendarEntry> findByOrganizationIdAndCalendarIdOrderByHolidayDateAsc(UUID organizationId, UUID calendarId);

    Optional<HolidayCalendarEntry> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByOrganizationIdAndCalendarIdAndHolidayDate(UUID organizationId, UUID calendarId, LocalDate holidayDate);

    @Query("""
            SELECT e FROM HolidayCalendarEntry e
            WHERE e.organizationId = :orgId
              AND e.calendarId IN :calendarIds
              AND e.holidayDate >= :startDate
              AND e.holidayDate <= :endDate
              AND e.holidayType <> com.virtualca.model.hr.HolidayType.OPTIONAL
            """)
    List<HolidayCalendarEntry> findMandatoryHolidaysInRange(
            @Param("orgId") UUID orgId,
            @Param("calendarIds") Collection<UUID> calendarIds,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
