package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstReturnPeriod;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GstReturnPeriodRepository extends JpaRepository<GstReturnPeriod, UUID> {

    List<GstReturnPeriod> findByOrganizationIdOrderByStartDateDesc(UUID organizationId);

    Optional<GstReturnPeriod> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM GstReturnPeriod p WHERE p.id = :id AND p.organizationId = :orgId")
    Optional<GstReturnPeriod> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID orgId);

    boolean existsByOrganizationIdAndPeriodCode(UUID organizationId, String periodCode);

    @Query("""
            SELECT p FROM GstReturnPeriod p
            WHERE p.organizationId = :orgId
              AND p.startDate <= :docDate
              AND p.endDate >= :docDate
            ORDER BY p.startDate DESC
            """)
    List<GstReturnPeriod> findByOrganizationIdAndDateWithin(@Param("orgId") UUID orgId, @Param("docDate") LocalDate docDate);
}
