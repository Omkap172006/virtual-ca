package com.virtualca.repository.hr;

import com.virtualca.model.hr.EmployeeSalaryAssignment;
import com.virtualca.model.hr.SalaryAssignmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmployeeSalaryAssignmentRepository extends JpaRepository<EmployeeSalaryAssignment, UUID> {

    List<EmployeeSalaryAssignment> findByOrganizationIdAndEmployeeIdOrderByEffectiveFromDesc(
            UUID organizationId, UUID employeeId);

    Optional<EmployeeSalaryAssignment> findByIdAndOrganizationIdAndEmployeeId(
            UUID id, UUID organizationId, UUID employeeId);

    List<EmployeeSalaryAssignment> findByOrganizationIdAndEmployeeIdAndStatusNot(
            UUID organizationId, UUID employeeId, SalaryAssignmentStatus excludedStatus);
}
