package com.virtualca.service.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.*;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class LeaveBalanceService {

    private final LeaveBalanceRepository balanceRepository;
    private final LeaveBalanceTransactionRepository txRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final EmployeeRepository employeeRepository;
    private final AuditLogService auditLogService;

    public LeaveBalanceService(LeaveBalanceRepository balanceRepository,
                               LeaveBalanceTransactionRepository txRepository,
                               LeaveTypeRepository leaveTypeRepository,
                               EmployeeRepository employeeRepository,
                               AuditLogService auditLogService) {
        this.balanceRepository = balanceRepository;
        this.txRepository = txRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.employeeRepository = employeeRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<LeaveBalanceResponse> listForEmployee(UUID organizationId, UUID employeeId, int leaveYear) {
        Employee emp = employeeRepository.findByIdAndOrganizationId(employeeId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        Map<UUID, LeaveType> typeMap = leaveTypeRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(LeaveType::getId, t -> t));
        return balanceRepository.findByOrganizationIdAndEmployeeIdAndLeaveYearOrderByCreatedAtAsc(organizationId, employeeId, leaveYear)
                .stream()
                .map(b -> toResponse(b, emp, typeMap.get(b.getLeaveTypeId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LeaveBalanceResponse> listForOrg(UUID organizationId, int leaveYear) {
        Map<UUID, Employee> empMap = employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(Employee::getId, e -> e));
        Map<UUID, LeaveType> typeMap = leaveTypeRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(LeaveType::getId, t -> t));
        return balanceRepository.findByOrganizationIdAndLeaveYearOrderByEmployeeIdAsc(organizationId, leaveYear)
                .stream()
                .map(b -> toResponse(b, empMap.get(b.getEmployeeId()), typeMap.get(b.getLeaveTypeId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LeaveBalanceTransactionResponse> listTransactions(UUID organizationId, UUID balanceId) {
        LeaveBalance bal = balanceRepository.findById(balanceId)
                .filter(b -> organizationId.equals(b.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("Leave balance not found"));
        return txRepository.findByOrganizationIdAndLeaveBalanceIdOrderByCreatedAtDesc(organizationId, bal.getId())
                .stream().map(this::toTxResponse).toList();
    }

    @Transactional
    public LeaveBalanceResponse recordOpeningBalance(UUID organizationId, LeaveBalanceOpeningRequest req,
                                                     UUID actorId, String actorEmail) {
        Employee emp = employeeRepository.findByIdAndOrganizationIdForUpdate(req.getEmployeeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(req.getLeaveTypeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));
        BigDecimal days = scale(req.getDays());
        if (days.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Opening balance cannot be negative");
        }

        LeaveBalance bal = getOrCreateForUpdate(organizationId, emp.getId(), lt.getId(), req.getLeaveYear());
        if (txRepository.existsByOrganizationIdAndLeaveBalanceIdAndTransactionType(
                organizationId, bal.getId(), LeaveTransactionType.OPENING)) {
            throw new IllegalStateException("Opening balance has already been recorded for this employee, leave type, and year");
        }

        bal.setOpeningBalance(days);
        recomputeClosing(bal, lt);
        LeaveBalance saved = balanceRepository.save(bal);
        appendTx(organizationId, saved, LeaveTransactionType.OPENING, days, "OPENING_BALANCE",
                String.valueOf(req.getLeaveYear()), req.getRemarks(), actorId);

        auditLogService.logEvent(organizationId, actorId, actorEmail, "LEAVE_OPENING_BALANCE_RECORDED",
                "Recorded opening balance of " + days + " days (" + lt.getCode() + ", " + req.getLeaveYear() + ") for " + emp.getEmployeeCode());
        return toResponse(saved, emp, lt);
    }

    @Transactional
    public LeaveBalanceResponse recordAccrual(UUID organizationId, LeaveBalanceAccrualRequest req,
                                              UUID actorId, String actorEmail) {
        Employee emp = employeeRepository.findByIdAndOrganizationIdForUpdate(req.getEmployeeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(req.getLeaveTypeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));
        BigDecimal days = scale(req.getDays());
        if (days.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Accrual days must be positive");
        }
        String refId = req.getReferenceId().trim();

        LeaveBalance bal = getOrCreateForUpdate(organizationId, emp.getId(), lt.getId(), req.getLeaveYear());
        if (txRepository.existsByOrganizationIdAndLeaveBalanceIdAndTransactionTypeAndReferenceId(
                organizationId, bal.getId(), LeaveTransactionType.ACCRUAL, refId)) {
            throw new IllegalStateException("Duplicate accrual transaction for referenceId: " + refId);
        }

        bal.setAccruedDays(bal.getAccruedDays().add(days));
        recomputeClosing(bal, lt);
        LeaveBalance saved = balanceRepository.save(bal);
        appendTx(organizationId, saved, LeaveTransactionType.ACCRUAL, days, "ACCRUAL_RUN", refId, req.getRemarks(), actorId);

        auditLogService.logEvent(organizationId, actorId, actorEmail, "LEAVE_ACCRUAL_RECORDED",
                "Accrued " + days + " days (" + lt.getCode() + ", ref=" + refId + ") for " + emp.getEmployeeCode());
        return toResponse(saved, emp, lt);
    }

    @Transactional
    public LeaveBalanceResponse adjustBalance(UUID organizationId, LeaveBalanceAdjustmentRequest req,
                                              UUID actorId, String actorEmail) {
        if (req.getRemarks() == null || req.getRemarks().isBlank()) {
            throw new IllegalArgumentException("Remarks are required for balance adjustments");
        }
        Employee emp = employeeRepository.findByIdAndOrganizationIdForUpdate(req.getEmployeeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(req.getLeaveTypeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));
        BigDecimal delta = scale(req.getDays());
        if (delta.compareTo(BigDecimal.ZERO) == 0) {
            throw new IllegalArgumentException("Adjustment days cannot be zero");
        }

        LeaveBalance bal = getOrCreateForUpdate(organizationId, emp.getId(), lt.getId(), req.getLeaveYear());
        BigDecimal nextAccrued = bal.getAccruedDays();
        BigDecimal nextUsed = bal.getUsedDays();
        if (delta.compareTo(BigDecimal.ZERO) > 0) {
            nextAccrued = nextAccrued.add(delta);
        } else {
            nextUsed = nextUsed.add(delta.abs());
        }
        BigDecimal nextClosing = bal.getOpeningBalance()
                .add(nextAccrued)
                .subtract(nextUsed)
                .subtract(bal.getLapsedDays())
                .setScale(2, RoundingMode.HALF_UP);
        if (!lt.isAllowNegativeBalance() && nextClosing.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Negative leave balance is not permitted for leave type " + lt.getCode());
        }
        if (!lt.isAllowNegativeBalance() && nextClosing.subtract(bal.getPendingDays()).compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Adjustment would result in a negative available balance for leave type " + lt.getCode());
        }
        bal.setAccruedDays(nextAccrued);
        bal.setUsedDays(nextUsed);
        bal.setClosingBalance(nextClosing);
        LeaveBalance saved = balanceRepository.save(bal);
        appendTx(organizationId, saved, LeaveTransactionType.ADJUSTMENT, delta, "MANUAL_ADJUSTMENT",
                UUID.randomUUID().toString(), req.getRemarks().trim(), actorId);

        auditLogService.logEvent(organizationId, actorId, actorEmail, "LEAVE_BALANCE_ADJUSTED",
                "Adjusted balance by " + delta + " days (" + lt.getCode() + ", " + req.getLeaveYear() + ") for " + emp.getEmployeeCode());
        return toResponse(saved, emp, lt);
    }

    @Transactional
    public void reservePending(UUID organizationId, Employee emp, LeaveType lt, int leaveYear, BigDecimal days) {
        BigDecimal qty = scale(days);
        LeaveBalance bal = getOrCreateForUpdate(organizationId, emp.getId(), lt.getId(), leaveYear);
        BigDecimal projectedAvailable = bal.getClosingBalance().subtract(bal.getPendingDays().add(qty));
        if (!lt.isAllowNegativeBalance() && projectedAvailable.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException(
                    "Insufficient leave balance for " + lt.getCode() + " (available: "
                            + bal.getClosingBalance().subtract(bal.getPendingDays()) + ", requested: " + qty + ")");
        }
        bal.setPendingDays(bal.getPendingDays().add(qty));
        balanceRepository.save(bal);
    }

    @Transactional
    public void releasePending(UUID organizationId, Employee emp, LeaveType lt, int leaveYear, BigDecimal days) {
        BigDecimal qty = scale(days);
        LeaveBalance bal = getOrCreateForUpdate(organizationId, emp.getId(), lt.getId(), leaveYear);
        BigDecimal nextPending = bal.getPendingDays().subtract(qty).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        bal.setPendingDays(nextPending);
        balanceRepository.save(bal);
    }

    @Transactional
    public void commitApprovalDebit(UUID organizationId, Employee emp, LeaveType lt, int leaveYear,
                                    BigDecimal days, UUID applicationId, UUID actorId) {
        BigDecimal qty = scale(days);
        String refId = applicationId.toString();
        LeaveBalance bal = getOrCreateForUpdate(organizationId, emp.getId(), lt.getId(), leaveYear);
        if (txRepository.existsByOrganizationIdAndLeaveBalanceIdAndTransactionTypeAndReferenceId(
                organizationId, bal.getId(), LeaveTransactionType.DEBIT, refId)) {
            throw new IllegalStateException("Leave debit transaction already exists for application " + refId);
        }
        BigDecimal nextPending = bal.getPendingDays().subtract(qty).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal nextUsed = bal.getUsedDays().add(qty).setScale(2, RoundingMode.HALF_UP);
        BigDecimal nextClosing = bal.getOpeningBalance()
                .add(bal.getAccruedDays())
                .subtract(nextUsed)
                .subtract(bal.getLapsedDays())
                .setScale(2, RoundingMode.HALF_UP);
        if (!lt.isAllowNegativeBalance() && nextClosing.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Insufficient leave balance to approve application for " + lt.getCode());
        }
        bal.setPendingDays(nextPending);
        bal.setUsedDays(nextUsed);
        bal.setClosingBalance(nextClosing);
        LeaveBalance saved = balanceRepository.save(bal);
        appendTx(organizationId, saved, LeaveTransactionType.DEBIT, qty.negate(), "LEAVE_APPLICATION",
                refId, "Approved leave debit", actorId);
    }

    @Transactional
    public void reverseApprovedDebit(UUID organizationId, Employee emp, LeaveType lt, int leaveYear,
                                     BigDecimal days, UUID applicationId, String reason, UUID actorId) {
        BigDecimal qty = scale(days);
        String refId = applicationId.toString();
        LeaveBalance bal = getOrCreateForUpdate(organizationId, emp.getId(), lt.getId(), leaveYear);
        if (txRepository.existsByOrganizationIdAndLeaveBalanceIdAndTransactionTypeAndReferenceId(
                organizationId, bal.getId(), LeaveTransactionType.REVERSAL, refId)) {
            throw new IllegalStateException("Leave reversal transaction already exists for application " + refId);
        }
        BigDecimal nextUsed = bal.getUsedDays().subtract(qty).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal nextClosing = bal.getOpeningBalance()
                .add(bal.getAccruedDays())
                .subtract(nextUsed)
                .subtract(bal.getLapsedDays())
                .setScale(2, RoundingMode.HALF_UP);
        bal.setUsedDays(nextUsed);
        bal.setClosingBalance(nextClosing);
        LeaveBalance saved = balanceRepository.save(bal);
        appendTx(organizationId, saved, LeaveTransactionType.REVERSAL, qty, "LEAVE_APPLICATION",
                refId, reason != null && !reason.isBlank() ? reason.trim() : "Approved leave cancelled", actorId);
    }

    private LeaveBalance getOrCreateForUpdate(UUID orgId, UUID empId, UUID leaveTypeId, int leaveYear) {
        return balanceRepository.findForUpdate(orgId, empId, leaveTypeId, leaveYear)
                .orElseGet(() -> {
                    LeaveBalance b = new LeaveBalance();
                    b.setOrganizationId(orgId);
                    b.setEmployeeId(empId);
                    b.setLeaveTypeId(leaveTypeId);
                    b.setLeaveYear(leaveYear);
                    b.setOpeningBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                    b.setAccruedDays(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                    b.setUsedDays(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                    b.setPendingDays(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                    b.setLapsedDays(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                    b.setClosingBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                    return balanceRepository.saveAndFlush(b);
                });
    }

    private void recomputeClosing(LeaveBalance bal, LeaveType lt) {
        BigDecimal closing = bal.getOpeningBalance()
                .add(bal.getAccruedDays())
                .subtract(bal.getUsedDays())
                .subtract(bal.getLapsedDays())
                .setScale(2, RoundingMode.HALF_UP);
        if (!lt.isAllowNegativeBalance() && closing.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Negative leave balance is not permitted for leave type " + lt.getCode());
        }
        bal.setClosingBalance(closing);
    }

    private void appendTx(UUID orgId, LeaveBalance bal, LeaveTransactionType type, BigDecimal days,
                          String refType, String refId, String remarks, UUID actorId) {
        LeaveBalanceTransaction tx = new LeaveBalanceTransaction();
        tx.setOrganizationId(orgId);
        tx.setLeaveBalanceId(bal.getId());
        tx.setEmployeeId(bal.getEmployeeId());
        tx.setLeaveTypeId(bal.getLeaveTypeId());
        tx.setLeaveYear(bal.getLeaveYear());
        tx.setTransactionType(type);
        tx.setDays(scale(days));
        tx.setReferenceType(refType);
        tx.setReferenceId(refId);
        tx.setRemarks(remarks != null && !remarks.isBlank() ? remarks.trim() : null);
        tx.setCreatedBy(actorId);
        txRepository.save(tx);
    }

    private BigDecimal scale(BigDecimal val) {
        return (val != null ? val : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private LeaveBalanceResponse toResponse(LeaveBalance b, Employee emp, LeaveType lt) {
        LeaveBalanceResponse r = new LeaveBalanceResponse();
        r.setId(b.getId());
        r.setOrganizationId(b.getOrganizationId());
        r.setEmployeeId(b.getEmployeeId());
        r.setEmployeeCode(emp != null ? emp.getEmployeeCode() : null);
        r.setEmployeeName(emp != null ? emp.getFirstName() + " " + emp.getLastName() : null);
        r.setLeaveTypeId(b.getLeaveTypeId());
        r.setLeaveTypeCode(lt != null ? lt.getCode() : null);
        r.setLeaveTypeName(lt != null ? lt.getName() : null);
        r.setPaid(lt != null && lt.isPaid());
        r.setAllowNegativeBalance(lt != null && lt.isAllowNegativeBalance());
        r.setLeaveYear(b.getLeaveYear());
        r.setOpeningBalance(b.getOpeningBalance());
        r.setAccruedDays(b.getAccruedDays());
        r.setUsedDays(b.getUsedDays());
        r.setPendingDays(b.getPendingDays());
        r.setLapsedDays(b.getLapsedDays());
        r.setClosingBalance(b.getClosingBalance());
        r.setAvailableDays(b.getClosingBalance().subtract(b.getPendingDays()).setScale(2, RoundingMode.HALF_UP));
        r.setVersion(b.getVersion());
        r.setUpdatedAt(b.getUpdatedAt());
        return r;
    }

    private LeaveBalanceTransactionResponse toTxResponse(LeaveBalanceTransaction tx) {
        LeaveBalanceTransactionResponse r = new LeaveBalanceTransactionResponse();
        r.setId(tx.getId());
        r.setLeaveBalanceId(tx.getLeaveBalanceId());
        r.setEmployeeId(tx.getEmployeeId());
        r.setLeaveTypeId(tx.getLeaveTypeId());
        r.setLeaveYear(tx.getLeaveYear());
        r.setTransactionType(tx.getTransactionType());
        r.setDays(tx.getDays());
        r.setReferenceType(tx.getReferenceType());
        r.setReferenceId(tx.getReferenceId());
        r.setRemarks(tx.getRemarks());
        r.setCreatedBy(tx.getCreatedBy());
        r.setCreatedAt(tx.getCreatedAt());
        return r;
    }
}
