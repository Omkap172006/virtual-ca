package com.virtualca.repository.hr;

import com.virtualca.model.hr.OptionalHolidaySelection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OptionalHolidaySelectionRepository extends JpaRepository<OptionalHolidaySelection, UUID> {

    Optional<OptionalHolidaySelection> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<OptionalHolidaySelection> findByOrganizationIdAndEmployeeIdAndHolidayEntryId(
            UUID organizationId, UUID employeeId, UUID holidayEntryId);

    List<OptionalHolidaySelection> findByOrganizationIdAndEmployeeIdOrderByHolidayDateAsc(
            UUID organizationId, UUID employeeId);

    List<OptionalHolidaySelection> findByOrganizationIdOrderByHolidayDateDesc(UUID organizationId);

    List<OptionalHolidaySelection> findByOrganizationIdAndEmployeeIdAndStatusAndHolidayDateBetween(
            UUID organizationId, UUID employeeId, String status, LocalDate startDate, LocalDate endDate);
}
