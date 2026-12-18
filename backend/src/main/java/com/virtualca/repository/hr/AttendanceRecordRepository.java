package com.virtualca.repository.hr;

import com.virtualca.model.hr.AttendanceRecord;
import com.virtualca.model.hr.AttendanceSource;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, UUID> {

    Optional<AttendanceRecord> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<AttendanceRecord> findByOrganizationIdAndEmployeeIdAndAttendanceDate(
            UUID organizationId, UUID employeeId, LocalDate attendanceDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM AttendanceRecord r WHERE r.id = :id AND r.organizationId = :orgId")
    Optional<AttendanceRecord> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID orgId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM AttendanceRecord r WHERE r.organizationId = :orgId AND r.employeeId = :empId AND r.attendanceDate = :date")
    Optional<AttendanceRecord> findByOrgEmployeeDateForUpdate(
            @Param("orgId") UUID orgId,
            @Param("empId") UUID empId,
            @Param("date") LocalDate date);

    List<AttendanceRecord> findByOrganizationIdAndEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
            UUID organizationId, UUID employeeId, LocalDate startDate, LocalDate endDate);

    List<AttendanceRecord> findByOrganizationIdAndAttendanceDateOrderByEmployeeIdAsc(
            UUID organizationId, LocalDate attendanceDate);

    List<AttendanceRecord> findByOrganizationIdAndAttendanceDateBetweenOrderByAttendanceDateAscEmployeeIdAsc(
            UUID organizationId, LocalDate startDate, LocalDate endDate);

    List<AttendanceRecord> findByOrganizationIdAndSourceAndSourceReferenceId(
            UUID organizationId, AttendanceSource source, UUID sourceReferenceId);
}
