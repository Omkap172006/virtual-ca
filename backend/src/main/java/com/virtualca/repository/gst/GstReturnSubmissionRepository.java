package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstReturnSubmission;
import com.virtualca.model.gst.GstReturnSubmissionStatus;
import com.virtualca.model.gst.GstReturnType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GstReturnSubmissionRepository extends JpaRepository<GstReturnSubmission, UUID> {

    List<GstReturnSubmission> findByOrganizationIdAndReturnPeriodIdOrderByReturnTypeAscRevisionNumberDesc(
            UUID organizationId, UUID returnPeriodId);

    Optional<GstReturnSubmission> findTopByOrganizationIdAndReturnPeriodIdAndReturnTypeOrderByRevisionNumberDesc(
            UUID organizationId, UUID returnPeriodId, GstReturnType returnType);

    boolean existsByOrganizationIdAndReturnPeriodIdAndReturnTypeAndStatusIn(
            UUID organizationId, UUID returnPeriodId, GstReturnType returnType, List<GstReturnSubmissionStatus> statuses);

    boolean existsByOrganizationIdAndReturnPeriodIdAndStatusIn(
            UUID organizationId, UUID returnPeriodId, List<GstReturnSubmissionStatus> statuses);

    List<GstReturnSubmission> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
}
