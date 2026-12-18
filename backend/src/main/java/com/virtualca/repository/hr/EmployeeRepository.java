package com.virtualca.repository.hr;

import com.virtualca.model.hr.Employee;
import com.virtualca.model.hr.EmploymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmployeeRepository extends JpaRepository<Employee, UUID> {

    List<Employee> findByOrganizationIdOrderByEmployeeCodeAsc(UUID organizationId);

    Optional<Employee> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Employee e WHERE e.id = :id AND e.organizationId = :orgId")
    Optional<Employee> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID orgId);

    boolean existsByOrganizationIdAndEmployeeCodeIgnoreCase(UUID organizationId, String employeeCode);

    boolean existsByOrganizationIdAndEmployeeCodeIgnoreCaseAndIdNot(UUID organizationId, String employeeCode, UUID id);

    boolean existsByOrganizationIdAndDepartmentId(UUID organizationId, UUID departmentId);

    boolean existsByOrganizationIdAndDesignationId(UUID organizationId, UUID designationId);

    boolean existsByOrganizationIdAndUserId(UUID organizationId, UUID userId);

    Optional<Employee> findByOrganizationIdAndUserId(UUID organizationId, UUID userId);

    boolean existsByOrganizationIdAndUserIdAndIdNot(UUID organizationId, UUID userId, UUID id);

    @Query("""
            SELECT e FROM Employee e
            WHERE e.organizationId = :orgId
              AND (:status IS NULL OR e.employmentStatus = :status)
              AND (:departmentId IS NULL OR e.departmentId = :departmentId)
              AND (:designationId IS NULL OR e.designationId = :designationId)
              AND (
                :search IS NULL
                OR LOWER(e.employeeCode) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(e.firstName) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(e.lastName) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(e.workEmail) LIKE LOWER(CONCAT('%', :search, '%'))
              )
            """)
    Page<Employee> searchEmployees(
            @Param("orgId") UUID orgId,
            @Param("status") EmploymentStatus status,
            @Param("departmentId") UUID departmentId,
            @Param("designationId") UUID designationId,
            @Param("search") String search,
            Pageable pageable);
}
