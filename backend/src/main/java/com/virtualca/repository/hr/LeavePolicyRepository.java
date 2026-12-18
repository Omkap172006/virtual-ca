package com.virtualca.repository.hr;

import com.virtualca.model.hr.EmploymentType;
import com.virtualca.model.hr.LeavePolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeavePolicyRepository extends JpaRepository<LeavePolicy, UUID> {

    List<LeavePolicy> findByOrganizationIdOrderByEffectiveFromDesc(UUID organizationId);

    Optional<LeavePolicy> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Query("""
            SELECT p FROM LeavePolicy p
            WHERE p.organizationId = :orgId
              AND p.leaveTypeId = :leaveTypeId
              AND p.active = true
              AND (:excludeId IS NULL OR p.id <> :excludeId)
              AND ((:empType IS NULL AND p.employmentType IS NULL) OR p.employmentType = :empType)
              AND ((:deptId IS NULL AND p.departmentId IS NULL) OR p.departmentId = :deptId)
              AND (p.effectiveTo IS NULL OR p.effectiveTo >= :fromDate)
              AND (:toDate IS NULL OR p.effectiveFrom <= :toDate)
            """)
    List<LeavePolicy> findOverlappingPolicies(
            @Param("orgId") UUID orgId,
            @Param("leaveTypeId") UUID leaveTypeId,
            @Param("empType") EmploymentType employmentType,
            @Param("deptId") UUID departmentId,
            @Param("fromDate") LocalDate effectiveFrom,
            @Param("toDate") LocalDate effectiveTo,
            @Param("excludeId") UUID excludeId);

    @Query("""
            SELECT p FROM LeavePolicy p
            WHERE p.organizationId = :orgId
              AND p.leaveTypeId = :leaveTypeId
              AND p.active = true
              AND p.effectiveFrom <= :asOfDate
              AND (p.effectiveTo IS NULL OR p.effectiveTo >= :asOfDate)
              AND (p.employmentType IS NULL OR p.employmentType = :empType)
              AND (p.departmentId IS NULL OR p.departmentId = :deptId)
            ORDER BY
              CASE WHEN p.departmentId IS NOT NULL THEN 1 ELSE 0 END DESC,
              CASE WHEN p.employmentType IS NOT NULL THEN 1 ELSE 0 END DESC,
              p.effectiveFrom DESC
            """)
    List<LeavePolicy> findApplicablePolicies(
            @Param("orgId") UUID orgId,
            @Param("leaveTypeId") UUID leaveTypeId,
            @Param("empType") EmploymentType employmentType,
            @Param("deptId") UUID departmentId,
            @Param("asOfDate") LocalDate asOfDate);
}
