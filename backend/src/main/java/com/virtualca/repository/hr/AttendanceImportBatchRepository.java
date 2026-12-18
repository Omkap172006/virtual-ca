package com.virtualca.repository.hr;

import com.virtualca.model.hr.AttendanceImportBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceImportBatchRepository extends JpaRepository<AttendanceImportBatch, UUID> {

    List<AttendanceImportBatch> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);

    Optional<AttendanceImportBatch> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByOrganizationIdAndFileHashAndStatus(UUID organizationId, String fileHash, String status);
}
