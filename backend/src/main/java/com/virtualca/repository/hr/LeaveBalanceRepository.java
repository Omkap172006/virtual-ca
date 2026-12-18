package com.virtualca.repository.hr;

import com.virtualca.model.hr.LeaveBalance;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, UUID> {

    Optional<LeaveBalance> findByOrganizationIdAndEmployeeIdAndLeaveTypeIdAndLeaveYear(
            UUID organizationId, UUID employeeId, UUID leaveTypeId, int leaveYear);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT b FROM LeaveBalance b
            WHERE b.organizationId = :orgId
              AND b.employeeId = :empId
              AND b.leaveTypeId = :typeId
              AND b.leaveYear = :year
            """)
    Optional<LeaveBalance> findForUpdate(
            @Param("orgId") UUID orgId,
            @Param("empId") UUID employeeId,
            @Param("typeId") UUID leaveTypeId,
            @Param("year") int leaveYear);

    List<LeaveBalance> findByOrganizationIdAndEmployeeIdAndLeaveYearOrderByCreatedAtAsc(
            UUID organizationId, UUID employeeId, int leaveYear);

    List<LeaveBalance> findByOrganizationIdAndLeaveYearOrderByEmployeeIdAsc(
            UUID organizationId, int leaveYear);
}
