package com.virtualca.repository.hr;

import com.virtualca.model.hr.AttendanceImportRow;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AttendanceImportRowRepository extends JpaRepository<AttendanceImportRow, UUID> {

    List<AttendanceImportRow> findByOrganizationIdAndBatchIdOrderByRowNumberAsc(UUID organizationId, UUID batchId);

    List<AttendanceImportRow> findByOrganizationIdAndBatchIdAndRowStatusOrderByRowNumberAsc(
            UUID organizationId, UUID batchId, String rowStatus);
}
