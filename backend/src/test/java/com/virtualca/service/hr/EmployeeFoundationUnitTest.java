package com.virtualca.service.hr;

import com.virtualca.dto.hr.EmployeeRequest;
import com.virtualca.model.Organization;
import com.virtualca.model.hr.Department;
import com.virtualca.model.hr.Designation;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.hr.DepartmentRepository;
import com.virtualca.repository.hr.DesignationRepository;
import com.virtualca.repository.hr.EmployeeRepository;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.gst.CredentialEncryptionService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmployeeFoundationUnitTest {

    @Test
    void panValidator_normalizesMasksAndRejectsInvalid() {
        assertEquals("ABCDE1234F", PanValidator.validateAndNormalize(" abcde1234f "));
        assertEquals("XXXXXX234F", PanValidator.mask("ABCDE1234F"));
        assertThrows(IllegalArgumentException.class, () -> PanValidator.validateAndNormalize("INVALID123"));
        assertThrows(IllegalArgumentException.class, () -> PanValidator.validateAndNormalize("1234567890"));
    }

    @Test
    void employeeService_missingEncryptionKey_failsSafelyWhenStoringPanOrBank() {
        UUID orgId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        OrganizationRepository orgRepo = mock(OrganizationRepository.class);
        EmployeeRepository empRepo = mock(EmployeeRepository.class);
        DepartmentRepository deptRepo = mock(DepartmentRepository.class);
        DesignationRepository desigRepo = mock(DesignationRepository.class);
        OrganizationMemberRepository memberRepo = mock(OrganizationMemberRepository.class);
        AuditLogService audit = mock(AuditLogService.class);

        Organization org = new Organization();
        org.setId(orgId);
        org.setActive(true);
        when(orgRepo.findById(orgId)).thenReturn(Optional.of(org));
        when(empRepo.existsByOrganizationIdAndEmployeeCodeIgnoreCase(orgId, "EMP-001")).thenReturn(false);

        // Encryption key is unconfigured
        CredentialEncryptionService unconfiguredEnc = new CredentialEncryptionService("", "v1", false);
        unconfiguredEnc.init();

        EmployeeService service = new EmployeeService(
                empRepo, deptRepo, desigRepo, orgRepo, memberRepo, unconfiguredEnc, audit);

        EmployeeRequest req = baseRequest();
        req.setPan("ABCDE1234F");

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.createEmployee(orgId, req, actorId, "owner@test.in"));
        assertTrue(ex.getMessage().contains("encryption key is not configured"));
        verify(empRepo, never()).save(any());
    }

    @Test
    void departmentAndDesignation_blockDeleteWhenReferenced() {
        UUID orgId = UUID.randomUUID();
        UUID deptId = UUID.randomUUID();
        UUID desigId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();

        OrganizationRepository orgRepo = mock(OrganizationRepository.class);
        EmployeeRepository empRepo = mock(EmployeeRepository.class);
        DepartmentRepository deptRepo = mock(DepartmentRepository.class);
        DesignationRepository desigRepo = mock(DesignationRepository.class);
        AuditLogService audit = mock(AuditLogService.class);

        Organization org = new Organization();
        org.setId(orgId);
        org.setActive(true);
        when(orgRepo.findById(orgId)).thenReturn(Optional.of(org));

        Department dept = new Department();
        dept.setId(deptId);
        dept.setOrganizationId(orgId);
        dept.setCode("ENG");
        when(deptRepo.findByIdAndOrganizationId(deptId, orgId)).thenReturn(Optional.of(dept));
        when(empRepo.existsByOrganizationIdAndDepartmentId(orgId, deptId)).thenReturn(true);

        Designation desig = new Designation();
        desig.setId(desigId);
        desig.setOrganizationId(orgId);
        desig.setCode("SWE");
        when(desigRepo.findByIdAndOrganizationId(desigId, orgId)).thenReturn(Optional.of(desig));
        when(empRepo.existsByOrganizationIdAndDesignationId(orgId, desigId)).thenReturn(true);

        DepartmentService deptService = new DepartmentService(deptRepo, empRepo, orgRepo, audit);
        DesignationService desigService = new DesignationService(desigRepo, empRepo, orgRepo, audit);

        assertThrows(IllegalStateException.class,
                () -> deptService.deleteDepartment(orgId, deptId, actorId, "owner@test.in"));
        assertThrows(IllegalStateException.class,
                () -> desigService.deleteDesignation(orgId, desigId, actorId, "owner@test.in"));
    }

    private EmployeeRequest baseRequest() {
        EmployeeRequest r = new EmployeeRequest();
        r.setEmployeeCode("EMP-001");
        r.setFirstName("Aarav");
        r.setLastName("Kulkarni");
        r.setWorkEmail("aarav@test.in");
        r.setPhone("9876543210");
        r.setJoiningDate(LocalDate.of(2026, 4, 1));
        return r;
    }
}
