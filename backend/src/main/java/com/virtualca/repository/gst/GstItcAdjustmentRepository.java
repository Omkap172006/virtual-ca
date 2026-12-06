package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstItcAdjustment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface GstItcAdjustmentRepository extends JpaRepository<GstItcAdjustment, UUID> {

    Page<GstItcAdjustment> findByOrganizationIdAndReturnPeriodIdOrderByCreatedAtDesc(
            UUID organizationId, UUID returnPeriodId, Pageable pageable);
}
