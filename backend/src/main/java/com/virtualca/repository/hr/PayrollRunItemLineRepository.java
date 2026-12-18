package com.virtualca.repository.hr;

import com.virtualca.model.hr.PayrollRunItemLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PayrollRunItemLineRepository extends JpaRepository<PayrollRunItemLine, UUID> {

    List<PayrollRunItemLine> findByOrganizationIdAndPayrollRunItemIdOrderBySegmentStartAscDisplayOrderAsc(
            UUID organizationId, UUID payrollRunItemId);
}
