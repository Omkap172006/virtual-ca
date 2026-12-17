package com.virtualca.repository.hr;

import com.virtualca.model.hr.EmployeeSalaryAssignmentLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EmployeeSalaryAssignmentLineRepository extends JpaRepository<EmployeeSalaryAssignmentLine, UUID> {

    List<EmployeeSalaryAssignmentLine> findByOrganizationIdAndAssignmentIdOrderByDisplayOrderAsc(
            UUID organizationId, UUID assignmentId);
}
