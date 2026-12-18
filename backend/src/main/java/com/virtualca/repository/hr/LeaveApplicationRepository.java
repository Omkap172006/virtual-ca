package com.virtualca.repository.hr;

import com.virtualca.model.hr.LeaveApplication;
import com.virtualca.model.hr.LeaveApplicationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeaveApplicationRepository extends JpaRepository<LeaveApplication, UUID> {

    Optional<LeaveApplication> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM LeaveApplication a WHERE a.id = :id AND a.organizationId = :orgId")
    Optional<LeaveApplication> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID organizationId);

    List<LeaveApplication> findByOrganizationIdAndEmployeeIdOrderByStartDateDescCreatedAtDesc(
            UUID organizationId, UUID employeeId);

    @Query("""
            SELECT COUNT(a) > 0 FROM LeaveApplication a
            WHERE a.organizationId = :orgId
              AND a.employeeId = :empId
              AND (:excludeId IS NULL OR a.id <> :excludeId)
              AND a.status IN (com.virtualca.model.hr.LeaveApplicationStatus.SUBMITTED, com.virtualca.model.hr.LeaveApplicationStatus.APPROVED)
              AND a.startDate <= :endDate
              AND a.endDate >= :startDate
            """)
    boolean existsOverlappingActiveApplication(
            @Param("orgId") UUID orgId,
            @Param("empId") UUID employeeId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("excludeId") UUID excludeId);

    @Query("""
            SELECT a FROM LeaveApplication a
            WHERE a.organizationId = :orgId
              AND (:employeeId IS NULL OR a.employeeId = :employeeId)
              AND (:leaveTypeId IS NULL OR a.leaveTypeId = :leaveTypeId)
              AND (:status IS NULL OR a.status = :status)
              AND (:fromDate IS NULL OR a.endDate >= :fromDate)
              AND (:toDate IS NULL OR a.startDate <= :toDate)
            ORDER BY a.startDate DESC, a.createdAt DESC
            """)
    Page<LeaveApplication> searchApplications(
            @Param("orgId") UUID orgId,
            @Param("employeeId") UUID employeeId,
            @Param("leaveTypeId") UUID leaveTypeId,
            @Param("status") LeaveApplicationStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable);

    long countByOrganizationId(UUID organizationId);
}
