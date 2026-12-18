package com.virtualca.repository.hr;

import com.virtualca.model.hr.EmployeeTaxRegimeSelection;
import com.virtualca.model.hr.TaxRegimeSelectionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmployeeTaxRegimeSelectionRepository extends JpaRepository<EmployeeTaxRegimeSelection, UUID> {

    Optional<EmployeeTaxRegimeSelection> findByOrganizationIdAndEmployeeIdAndFinancialYearAndStatus(
            UUID organizationId, UUID employeeId, String financialYear, TaxRegimeSelectionStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM EmployeeTaxRegimeSelection s WHERE s.organizationId = :orgId AND s.employeeId = :empId " +
           "AND s.financialYear = :fy AND s.status = com.virtualca.model.hr.TaxRegimeSelectionStatus.ACTIVE")
    Optional<EmployeeTaxRegimeSelection> findActiveForUpdate(
            @Param("orgId") UUID organizationId, @Param("empId") UUID employeeId, @Param("fy") String financialYear);

    List<EmployeeTaxRegimeSelection> findByOrganizationIdAndEmployeeIdOrderByFinancialYearDescSelectedAtDesc(
            UUID organizationId, UUID employeeId);
}
