package com.virtualca.repository.hr;

import com.virtualca.model.hr.HolidayCalendar;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HolidayCalendarRepository extends JpaRepository<HolidayCalendar, UUID> {

    List<HolidayCalendar> findByOrganizationIdOrderByCodeAsc(UUID organizationId);

    Optional<HolidayCalendar> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    @Query("""
            SELECT c FROM HolidayCalendar c
            WHERE c.organizationId = :orgId
              AND c.active = true
              AND c.effectiveFrom <= :endDate
              AND (c.effectiveTo IS NULL OR c.effectiveTo >= :startDate)
              AND (c.departmentId IS NULL OR c.departmentId = :deptId)
            ORDER BY
              CASE WHEN c.departmentId IS NOT NULL THEN 1 ELSE 0 END DESC,
              c.effectiveFrom DESC
            """)
    List<HolidayCalendar> findApplicableCalendars(
            @Param("orgId") UUID orgId,
            @Param("deptId") UUID deptId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
