package com.virtualca.service.hr;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.hr.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.hr.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.hr.DepartmentRepository;
import com.virtualca.repository.hr.DesignationRepository;
import com.virtualca.repository.hr.EmployeeRepository;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.BankAccountService;
import com.virtualca.service.gst.CredentialEncryptionService;
import com.virtualca.service.gst.GstinValidator;
import com.virtualca.service.gst.IndianAddressValidator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final DesignationRepository designationRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final CredentialEncryptionService encryptionService;
    private final AuditLogService auditLogService;

    public EmployeeService(EmployeeRepository employeeRepository,
                           DepartmentRepository departmentRepository,
                           DesignationRepository designationRepository,
                           OrganizationRepository organizationRepository,
                           OrganizationMemberRepository memberRepository,
                           CredentialEncryptionService encryptionService,
                           AuditLogService auditLogService) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.designationRepository = designationRepository;
        this.organizationRepository = organizationRepository;
        this.memberRepository = memberRepository;
        this.encryptionService = encryptionService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<EmployeeResponse> searchEmployees(UUID organizationId,
                                                               EmploymentStatus status,
                                                               UUID departmentId,
                                                               UUID designationId,
                                                               String search,
                                                               int page,
                                                               int size,
                                                               String sortBy,
                                                               String sortDir) {
        ensureActiveOrg(organizationId);
        Sort sort = buildSort(sortBy, sortDir);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), sort);

        Page<Employee> result = employeeRepository.searchEmployees(
                organizationId, status, departmentId, designationId, trimToNull(search), pageable);

        Map<UUID, String> deptNames = departmentRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                .stream().collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));
        Map<UUID, String> desigNames = designationRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                .stream().collect(Collectors.toMap(Designation::getId, Designation::getName, (a, b) -> a));

        List<EmployeeResponse> items = result.getContent().stream()
                .map(e -> toResponse(e, deptNames.get(e.getDepartmentId()), desigNames.get(e.getDesignationId())))
                .toList();

        return new PaginatedResponse<>(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }

    @Transactional(readOnly = true)
    public EmployeeResponse getEmployee(UUID organizationId, UUID id) {
        ensureActiveOrg(organizationId);
        Employee e = employeeRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        return mapWithNames(organizationId, e);
    }

    @Transactional
    public EmployeeResponse createEmployee(UUID organizationId, EmployeeRequest request,
                                           UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        String code = normalizeCode(request.getEmployeeCode());
        if (employeeRepository.existsByOrganizationIdAndEmployeeCodeIgnoreCase(organizationId, code)) {
            throw new IllegalArgumentException("Employee code already exists: " + code);
        }

        Employee e = new Employee();
        e.setOrganizationId(organizationId);
        e.setEmployeeCode(code);
        e.setCreatedBy(actorUserId);

        applyRequest(organizationId, e, request, null, null);
        e.setUpdatedBy(actorUserId);

        Employee saved = employeeRepository.save(e);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_EMPLOYEE_CREATED",
                "Created employee " + saved.getEmployeeCode() + " (" + buildFullName(saved) + ")");
        return mapWithNames(organizationId, saved);
    }

    @Transactional
    public EmployeeResponse updateEmployee(UUID organizationId, UUID id, EmployeeRequest request,
                                           UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        Employee e = employeeRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        String code = normalizeCode(request.getEmployeeCode());
        if (employeeRepository.existsByOrganizationIdAndEmployeeCodeIgnoreCaseAndIdNot(organizationId, code, id)) {
            throw new IllegalArgumentException("Employee code already exists: " + code);
        }

        UUID previousDeptId = e.getDepartmentId();
        UUID previousDesigId = e.getDesignationId();
        e.setEmployeeCode(code);

        applyRequest(organizationId, e, request, previousDeptId, previousDesigId);
        e.setUpdatedBy(actorUserId);

        Employee saved = employeeRepository.save(e);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_EMPLOYEE_UPDATED",
                "Updated employee " + saved.getEmployeeCode() + " (" + buildFullName(saved) + ")");
        return mapWithNames(organizationId, saved);
    }

    @Transactional
    public EmployeeResponse updateStatus(UUID organizationId, UUID id, EmployeeStatusRequest request,
                                         UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        Employee e = employeeRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        EmploymentStatus previousStatus = e.getEmploymentStatus();
        EmploymentStatus nextStatus = request.getEmploymentStatus();

        if (nextStatus == EmploymentStatus.EXITED) {
            LocalDate exitDate = request.getExitDate() != null
                    ? request.getExitDate()
                    : (e.getExitDate() != null ? e.getExitDate() : LocalDate.now());
            if (exitDate.isBefore(e.getJoiningDate())) {
                throw new IllegalArgumentException("Exit date cannot precede joining date");
            }
            e.setExitDate(exitDate);
        } else if (request.getExitDate() != null) {
            if (request.getExitDate().isBefore(e.getJoiningDate())) {
                throw new IllegalArgumentException("Exit date cannot precede joining date");
            }
            e.setExitDate(request.getExitDate());
        } else if (previousStatus == EmploymentStatus.EXITED) {
            // Re-activating an exited employee clears exitDate unless explicitly supplied
            e.setExitDate(null);
        }

        e.setEmploymentStatus(nextStatus);
        e.setUpdatedBy(actorUserId);
        Employee saved = employeeRepository.save(e);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_EMPLOYEE_STATUS_CHANGED",
                "Changed status for employee " + saved.getEmployeeCode()
                        + " from " + previousStatus + " to " + nextStatus);
        return mapWithNames(organizationId, saved);
    }

    @Transactional
    public EmployeeSensitiveDetailsResponse revealSensitiveDetails(UUID organizationId, UUID id,
                                                                   UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        Employee e = employeeRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        EmployeeSensitiveDetailsResponse resp = new EmployeeSensitiveDetailsResponse();
        resp.setEmployeeId(e.getId());
        resp.setEmployeeCode(e.getEmployeeCode());
        resp.setPan(decryptIfPresent(e.getPanEnc()));
        resp.setBankAccountNumber(decryptIfPresent(e.getBankAccountEnc()));
        resp.setBankIfsc(e.getBankIfsc());
        resp.setBankAccountHolderName(e.getBankAccountHolderName());

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_EMPLOYEE_SENSITIVE_REVEALED",
                "Revealed sensitive PAN/bank details for employee " + e.getEmployeeCode());
        return resp;
    }

    private void applyRequest(UUID organizationId, Employee e, EmployeeRequest req,
                              UUID previousDeptId, UUID previousDesigId) {
        e.setFirstName(req.getFirstName().trim());
        e.setMiddleName(trimToNull(req.getMiddleName()));
        e.setLastName(req.getLastName().trim());
        e.setDateOfBirth(req.getDateOfBirth());
        e.setGender(trimToNull(req.getGender()));
        e.setWorkEmail(req.getWorkEmail().trim().toLowerCase(Locale.ROOT));
        e.setPersonalEmail(req.getPersonalEmail() != null && !req.getPersonalEmail().isBlank()
                ? req.getPersonalEmail().trim().toLowerCase(Locale.ROOT)
                : null);
        e.setPhone(req.getPhone().trim());
        e.setAlternatePhone(trimToNull(req.getAlternatePhone()));
        e.setAddressLine1(trimToNull(req.getAddressLine1()));
        e.setAddressLine2(trimToNull(req.getAddressLine2()));
        e.setCity(trimToNull(req.getCity()));

        String stateCode = trimToNull(req.getStateCode());
        if (stateCode != null && !GstinValidator.isValidStateCode(stateCode)) {
            throw new IllegalArgumentException("Invalid Indian state code: " + stateCode);
        }
        e.setStateCode(stateCode);

        String pincode = trimToNull(req.getPincode());
        e.setPincode(pincode != null ? IndianAddressValidator.normalizeAndValidatePincode(pincode, "PIN code") : null);

        if (req.getDepartmentId() != null) {
            Department dept = departmentRepository.findByIdAndOrganizationId(req.getDepartmentId(), organizationId)
                    .orElseThrow(() -> new IllegalArgumentException("Department does not belong to active organization"));
            if (!dept.isActive() && !req.getDepartmentId().equals(previousDeptId)) {
                throw new IllegalStateException("Cannot assign an inactive department: " + dept.getName());
            }
            e.setDepartmentId(dept.getId());
        } else {
            e.setDepartmentId(null);
        }

        if (req.getDesignationId() != null) {
            Designation desig = designationRepository.findByIdAndOrganizationId(req.getDesignationId(), organizationId)
                    .orElseThrow(() -> new IllegalArgumentException("Designation does not belong to active organization"));
            if (!desig.isActive() && !req.getDesignationId().equals(previousDesigId)) {
                throw new IllegalStateException("Cannot assign an inactive designation: " + desig.getName());
            }
            e.setDesignationId(desig.getId());
        } else {
            e.setDesignationId(null);
        }

        LocalDate joiningDate = req.getJoiningDate();
        LocalDate exitDate = req.getExitDate();
        if (exitDate != null && exitDate.isBefore(joiningDate)) {
            throw new IllegalArgumentException("Exit date cannot precede joining date");
        }
        e.setJoiningDate(joiningDate);
        e.setExitDate(exitDate);

        EmploymentStatus status = req.getEmploymentStatus() != null
                ? req.getEmploymentStatus()
                : (e.getEmploymentStatus() != null ? e.getEmploymentStatus() : EmploymentStatus.ACTIVE);
        if (status == EmploymentStatus.EXITED && e.getExitDate() == null) {
            e.setExitDate(LocalDate.now().isBefore(joiningDate) ? joiningDate : LocalDate.now());
        }
        e.setEmploymentStatus(status);
        e.setEmploymentType(req.getEmploymentType() != null ? req.getEmploymentType() : EmploymentType.FULL_TIME);
        e.setWorkLocation(trimToNull(req.getWorkLocation()));

        if (req.getUserId() != null) {
            if (!memberRepository.existsByUserIdAndOrganizationId(req.getUserId(), organizationId)) {
                throw new IllegalArgumentException("Linked user must be a member of the active organization");
            }
            boolean alreadyLinked = e.getId() == null
                    ? employeeRepository.existsByOrganizationIdAndUserId(organizationId, req.getUserId())
                    : employeeRepository.existsByOrganizationIdAndUserIdAndIdNot(organizationId, req.getUserId(), e.getId());
            if (alreadyLinked) {
                throw new IllegalArgumentException("User is already linked to another employee in this organization");
            }
            e.setUserId(req.getUserId());
        } else {
            e.setUserId(null);
        }

        // Sensitive bank account details (encrypted at rest)
        if (Boolean.TRUE.equals(req.getClearBankAccount())) {
            e.setBankAccountEnc(null);
            e.setBankAccountMasked(null);
        } else if (req.getBankAccountNumber() != null && !req.getBankAccountNumber().isBlank()) {
            BankAccountService.MaskedAccount masked = BankAccountService.maskAccountNumber(req.getBankAccountNumber());
            e.setBankAccountEnc(encryptionService.encrypt(req.getBankAccountNumber().trim()));
            e.setBankAccountMasked(masked.masked());
        }

        String ifsc = trimToNull(req.getBankIfsc());
        e.setBankIfsc(ifsc != null ? BankAccountService.validateAndNormalizeIfsc(ifsc) : null);
        e.setBankAccountHolderName(trimToNull(req.getBankAccountHolderName()));

        // Sensitive PAN (encrypted at rest)
        if (Boolean.TRUE.equals(req.getClearPan())) {
            e.setPanEnc(null);
            e.setPanMasked(null);
        } else if (req.getPan() != null && !req.getPan().isBlank()) {
            String normalizedPan = PanValidator.validateAndNormalize(req.getPan());
            e.setPanEnc(encryptionService.encrypt(normalizedPan));
            e.setPanMasked(PanValidator.mask(normalizedPan));
        }
    }

    private EmployeeResponse mapWithNames(UUID organizationId, Employee e) {
        String deptName = e.getDepartmentId() != null
                ? departmentRepository.findByIdAndOrganizationId(e.getDepartmentId(), organizationId)
                        .map(Department::getName).orElse(null)
                : null;
        String desigName = e.getDesignationId() != null
                ? designationRepository.findByIdAndOrganizationId(e.getDesignationId(), organizationId)
                        .map(Designation::getName).orElse(null)
                : null;
        return toResponse(e, deptName, desigName);
    }

    private String decryptIfPresent(String enc) {
        if (enc == null || enc.isBlank()) {
            return null;
        }
        return encryptionService.decrypt(enc);
    }

    private void ensureActiveOrg(UUID organizationId) {
        boolean active = organizationRepository.findById(organizationId)
                .map(Organization::isActive)
                .orElse(false);
        if (!active) {
            throw new ResourceNotFoundException("Organization not found or inactive");
        }
    }

    private static Sort buildSort(String sortBy, String sortDir) {
        String field = switch (sortBy != null ? sortBy : "employeeCode") {
            case "firstName", "lastName", "joiningDate", "employmentStatus", "createdAt" -> sortBy;
            default -> "employeeCode";
        };
        Sort.Direction dir = "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        return Sort.by(dir, field).and(Sort.by(Sort.Direction.ASC, "id"));
    }

    private static String normalizeCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Employee code is required");
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private static String trimToNull(String v) {
        return (v == null || v.isBlank()) ? null : v.trim();
    }

    private static String buildFullName(Employee e) {
        StringBuilder sb = new StringBuilder(e.getFirstName());
        if (e.getMiddleName() != null && !e.getMiddleName().isBlank()) {
            sb.append(' ').append(e.getMiddleName());
        }
        sb.append(' ').append(e.getLastName());
        return sb.toString();
    }

    public static EmployeeResponse toResponse(Employee e, String departmentName, String designationName) {
        EmployeeResponse r = new EmployeeResponse();
        r.setId(e.getId());
        r.setOrganizationId(e.getOrganizationId());
        r.setEmployeeCode(e.getEmployeeCode());
        r.setFirstName(e.getFirstName());
        r.setMiddleName(e.getMiddleName());
        r.setLastName(e.getLastName());
        r.setFullName(buildFullName(e));
        r.setDateOfBirth(e.getDateOfBirth());
        r.setGender(e.getGender());
        r.setWorkEmail(e.getWorkEmail());
        r.setPersonalEmail(e.getPersonalEmail());
        r.setPhone(e.getPhone());
        r.setAlternatePhone(e.getAlternatePhone());
        r.setAddressLine1(e.getAddressLine1());
        r.setAddressLine2(e.getAddressLine2());
        r.setCity(e.getCity());
        r.setStateCode(e.getStateCode());
        r.setPincode(e.getPincode());
        r.setDepartmentId(e.getDepartmentId());
        r.setDepartmentName(departmentName);
        r.setDesignationId(e.getDesignationId());
        r.setDesignationName(designationName);
        r.setJoiningDate(e.getJoiningDate());
        r.setExitDate(e.getExitDate());
        r.setEmploymentStatus(e.getEmploymentStatus());
        r.setEmploymentType(e.getEmploymentType());
        r.setWorkLocation(e.getWorkLocation());
        r.setUserId(e.getUserId());
        r.setHasBankAccount(e.getBankAccountEnc() != null && !e.getBankAccountEnc().isBlank());
        r.setBankAccountMasked(e.getBankAccountMasked());
        r.setBankIfsc(e.getBankIfsc());
        r.setBankAccountHolderName(e.getBankAccountHolderName());
        r.setHasPan(e.getPanEnc() != null && !e.getPanEnc().isBlank());
        r.setPanMasked(e.getPanMasked());
        r.setCreatedAt(e.getCreatedAt());
        r.setUpdatedAt(e.getUpdatedAt());
        return r;
    }
}
