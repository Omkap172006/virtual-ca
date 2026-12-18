package com.virtualca.service.hr;

import com.virtualca.dto.hr.LeaveBalanceAccrualRequest;
import com.virtualca.dto.hr.LeaveBalanceAdjustmentRequest;
import com.virtualca.dto.hr.LeaveBalanceOpeningRequest;
import com.virtualca.dto.hr.LeavePolicyRequest;
import com.virtualca.model.hr.*;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveStage15BUnitTest {

    @Mock private LeavePolicyRepository policyRepository;
    @Mock private LeaveTypeRepository leaveTypeRepository;
    @Mock private DepartmentRepository departmentRepository;
    @Mock private LeaveBalanceRepository balanceRepository;
    @Mock private LeaveBalanceTransactionRepository txRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private AuditLogService auditLogService;

    private final LeaveDayCalculator calculator = new LeaveDayCalculator();

    @Test
    void leaveDayCalculator_supportsFullHalfMultiDayAndRejectsInvalidCombinations() {
        LocalDate d1 = LocalDate.of(2026, 5, 11); // Monday
        LocalDate d3 = LocalDate.of(2026, 5, 13); // Wednesday

        assertEquals(new BigDecimal("1.00"), calculator.calculateDays(d1, d1, LeaveSession.FULL, LeaveSession.FULL, true));
        assertEquals(new BigDecimal("0.50"), calculator.calculateDays(d1, d1, LeaveSession.FIRST_HALF, LeaveSession.FIRST_HALF, true));
        assertEquals(new BigDecimal("0.50"), calculator.calculateDays(d1, d1, LeaveSession.SECOND_HALF, LeaveSession.SECOND_HALF, true));
        assertEquals(new BigDecimal("1.00"), calculator.calculateDays(d1, d1, LeaveSession.FIRST_HALF, LeaveSession.SECOND_HALF, true));
        assertEquals(new BigDecimal("2.00"), calculator.calculateDays(d1, d3, LeaveSession.SECOND_HALF, LeaveSession.FIRST_HALF, true));

        // Explicit weekend exclusion only when passed
        LocalDate fri = LocalDate.of(2026, 5, 15);
        LocalDate mon = LocalDate.of(2026, 5, 18);
        assertEquals(new BigDecimal("4.00"), calculator.calculateDays(fri, mon, LeaveSession.FULL, LeaveSession.FULL, true));
        assertEquals(new BigDecimal("2.00"), calculator.calculateDays(fri, mon, LeaveSession.FULL, LeaveSession.FULL, true,
                Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)));

        assertThrows(IllegalArgumentException.class, () -> calculator.calculateDays(d3, d1, LeaveSession.FULL, LeaveSession.FULL, true));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculateDays(d1, d1, LeaveSession.FIRST_HALF, LeaveSession.FIRST_HALF, false));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculateDays(d1, d1, LeaveSession.SECOND_HALF, LeaveSession.FIRST_HALF, true));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculateDays(d1, d3, LeaveSession.FIRST_HALF, LeaveSession.FULL, true));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculateDays(d1, d3, LeaveSession.FULL, LeaveSession.SECOND_HALF, true));
    }

    @Test
    void leavePolicyService_rejectsOverlappingActivePolicies() {
        UUID orgId = UUID.randomUUID();
        UUID ltId = UUID.randomUUID();
        LeavePolicyService service = new LeavePolicyService(policyRepository, leaveTypeRepository, departmentRepository, auditLogService);

        LeavePolicyRequest req = new LeavePolicyRequest();
        req.setLeaveTypeId(ltId);
        req.setPolicyName("Annual CL");
        req.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        req.setAnnualEntitlementDays(new BigDecimal("12"));
        req.setActive(true);

        when(policyRepository.findOverlappingPolicies(orgId, ltId, null, null, req.getEffectiveFrom(), null, null))
                .thenReturn(List.of(new LeavePolicy()));

        assertThrows(IllegalArgumentException.class, () -> service.create(orgId, req, UUID.randomUUID(), "a@b.com"));
    }

    @Test
    void leaveBalanceService_preventsDuplicatesAndRespectsNegativeBalancePolicy() {
        UUID orgId = UUID.randomUUID();
        UUID empId = UUID.randomUUID();
        UUID ltId = UUID.randomUUID();
        UUID balId = UUID.randomUUID();
        LeaveBalanceService service = new LeaveBalanceService(balanceRepository, txRepository, leaveTypeRepository, employeeRepository, auditLogService);

        Employee emp = new Employee(); emp.setId(empId); emp.setOrganizationId(orgId); emp.setEmployeeCode("E1"); emp.setFirstName("A"); emp.setLastName("B");
        LeaveType lt = new LeaveType(); lt.setId(ltId); lt.setOrganizationId(orgId); lt.setCode("CL"); lt.setName("Casual"); lt.setAllowNegativeBalance(false);
        LeaveBalance bal = new LeaveBalance(); bal.setId(balId); bal.setOrganizationId(orgId); bal.setEmployeeId(empId); bal.setLeaveTypeId(ltId); bal.setLeaveYear(2026);
        bal.setOpeningBalance(new BigDecimal("2.00")); bal.setClosingBalance(new BigDecimal("2.00"));

        when(employeeRepository.findByIdAndOrganizationIdForUpdate(empId, orgId)).thenReturn(Optional.of(emp));
        when(leaveTypeRepository.findByIdAndOrganizationId(ltId, orgId)).thenReturn(Optional.of(lt));
        when(balanceRepository.findForUpdate(orgId, empId, ltId, 2026)).thenReturn(Optional.of(bal));

        // Duplicate opening rejected
        when(txRepository.existsByOrganizationIdAndLeaveBalanceIdAndTransactionType(orgId, balId, LeaveTransactionType.OPENING)).thenReturn(true);
        LeaveBalanceOpeningRequest openReq = new LeaveBalanceOpeningRequest();
        openReq.setEmployeeId(empId); openReq.setLeaveTypeId(ltId); openReq.setLeaveYear(2026); openReq.setDays(new BigDecimal("5.00"));
        assertThrows(IllegalStateException.class, () -> service.recordOpeningBalance(orgId, openReq, UUID.randomUUID(), "a@b.com"));

        // Duplicate accrual ref rejected
        when(txRepository.existsByOrganizationIdAndLeaveBalanceIdAndTransactionTypeAndReferenceId(orgId, balId, LeaveTransactionType.ACCRUAL, "2026-05")).thenReturn(true);
        LeaveBalanceAccrualRequest accReq = new LeaveBalanceAccrualRequest();
        accReq.setEmployeeId(empId); accReq.setLeaveTypeId(ltId); accReq.setLeaveYear(2026); accReq.setDays(new BigDecimal("1.00")); accReq.setReferenceId("2026-05");
        assertThrows(IllegalStateException.class, () -> service.recordAccrual(orgId, accReq, UUID.randomUUID(), "a@b.com"));

        // Negative balance rejected when disallowed
        LeaveBalanceAdjustmentRequest adjReq = new LeaveBalanceAdjustmentRequest();
        adjReq.setEmployeeId(empId); adjReq.setLeaveTypeId(ltId); adjReq.setLeaveYear(2026); adjReq.setDays(new BigDecimal("-5.00")); adjReq.setRemarks("Deduction");
        assertThrows(IllegalStateException.class, () -> service.adjustBalance(orgId, adjReq, UUID.randomUUID(), "a@b.com"));

        // Allowed when leave type explicitly permits negative balance
        lt.setAllowNegativeBalance(true);
        when(balanceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        var res = service.adjustBalance(orgId, adjReq, UUID.randomUUID(), "a@b.com");
        assertEquals(new BigDecimal("-3.00"), res.getClosingBalance());
    }
}
