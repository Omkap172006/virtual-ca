package com.virtualca.repository.hr;

import com.virtualca.model.hr.EmployeeShiftAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmployeeShiftAssignmentRepository extends JpaRepository<EmployeeShiftAssignment, UUID> {

    Optional<EmployeeShiftAssignment> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<EmployeeShiftAssignment> findByOrganizationIdAndEmployeeIdOrderByEffectiveFromDescCreatedAtDesc(
            UUID organizationId, UUID employeeId);

    List<EmployeeShiftAssignment> findByOrganizationIdAndActiveTrueOrderByEffectiveFromDesc(UUID organizationId);

    @Query("""
            SELECT COUNT(a) > 0 FROM EmployeeShiftAssignment a
            WHERE a.organizationId = :orgId
              AND a.employeeId = :empId
              AND a.active = true
              AND (:excludeId IS NULL OR a.id <> :excludeId)
              AND (a.effectiveTo IS NULL OR a.effectiveTo >= :fromDate)
              AND (:toDate IS NULL OR a.effectiveFrom <= :toDate)
            """)
    boolean existsOverlappingActiveAssignment(
            @Param("orgId") UUID orgId,
            @Param("empId") UUID employeeId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("excludeId") UUID excludeId);

    @Query("""
            SELECT a FROM EmployeeShiftAssignment a
            WHERE a.organizationId = :orgId
              AND a.employeeId = :empId
              AND a.active = true
              AND a.effectiveFrom <= :targetDate
              AND (a.effectiveTo IS NULL OR a.effectiveTo >= :targetDate)
            ORDER BY a.effectiveFrom DESC
            """)
    List<EmployeeShiftAssignment> findEffectiveAssignmentsForDate(
            @Param("orgId") UUID orgId,
            @Param("empId") UUID employeeId,
            @Param("targetDate") LocalDate targetDate);
}
