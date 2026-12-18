package com.virtualca.repository.hr;

import com.virtualca.model.hr.AttendanceCorrectionHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface AttendanceCorrectionHistoryRepository extends JpaRepository<AttendanceCorrectionHistory, UUID> {

    List<AttendanceCorrectionHistory> findByOrganizationIdAndAttendanceRecordIdOrderByCorrectedAtDesc(
            UUID organizationId, UUID attendanceRecordId);

    @Query("""
            SELECT h FROM AttendanceCorrectionHistory h
            WHERE h.organizationId = :orgId
              AND (:employeeId IS NULL OR h.employeeId = :employeeId)
              AND (:startDate IS NULL OR h.attendanceDate >= :startDate)
              AND (:endDate IS NULL OR h.attendanceDate <= :endDate)
            ORDER BY h.correctedAt DESC
            """)
    List<AttendanceCorrectionHistory> searchHistory(
            @Param("orgId") UUID orgId,
            @Param("employeeId") UUID employeeId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
