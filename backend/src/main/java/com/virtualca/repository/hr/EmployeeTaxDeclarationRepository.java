package com.virtualca.repository.hr;

import com.virtualca.model.hr.EmployeeTaxDeclaration;
import com.virtualca.model.hr.TaxDeclarationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmployeeTaxDeclarationRepository extends JpaRepository<EmployeeTaxDeclaration, UUID> {

    Optional<EmployeeTaxDeclaration> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM EmployeeTaxDeclaration d WHERE d.id = :id AND d.organizationId = :orgId")
    Optional<EmployeeTaxDeclaration> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID organizationId);

    List<EmployeeTaxDeclaration> findByOrganizationIdAndEmployeeIdAndFinancialYearOrderByCreatedAtDesc(
            UUID organizationId, UUID employeeId, String financialYear);

    List<EmployeeTaxDeclaration> findByOrganizationIdAndEmployeeIdAndFinancialYearAndStatus(
            UUID organizationId, UUID employeeId, String financialYear, TaxDeclarationStatus status);

    List<EmployeeTaxDeclaration> findByOrganizationIdAndFinancialYearOrderByCreatedAtDesc(
            UUID organizationId, String financialYear);
}
