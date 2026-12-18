package com.virtualca.repository.hr;

import com.virtualca.model.hr.PayrollTaxSlab;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PayrollTaxSlabRepository extends JpaRepository<PayrollTaxSlab, UUID> {

    List<PayrollTaxSlab> findByOrganizationIdAndTaxConfigIdOrderByDisplayOrderAscLowerBoundAsc(
            UUID organizationId, UUID taxConfigId);

    void deleteByOrganizationIdAndTaxConfigId(UUID organizationId, UUID taxConfigId);
}
