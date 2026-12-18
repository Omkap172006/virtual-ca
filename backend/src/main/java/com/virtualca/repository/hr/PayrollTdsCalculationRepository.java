package com.virtualca.repository.hr;

import com.virtualca.model.hr.PayrollTdsCalculation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollTdsCalculationRepository extends JpaRepository<PayrollTdsCalculation, UUID> {

    Optional<PayrollTdsCalculation> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<PayrollTdsCalculation> findByOrganizationIdAndEmployeeIdAndFinancialYearOrderByCalculatedAtDesc(
            UUID organizationId, UUID employeeId, String financialYear);

    List<PayrollTdsCalculation> findByOrganizationIdAndPayrollRunIdOrderByCalculatedAtDesc(
            UUID organizationId, UUID payrollRunId);
}
