package com.virtualca.service.hr;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.hr.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.*;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.AccountingPeriodService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ExpenseClaimService {

    private final ExpenseClaimRepository claimRepository;
    private final ExpenseClaimLineRepository lineRepository;
    private final ExpenseCategoryRepository categoryRepository;
    private final EmployeeRepository employeeRepository;
    private final AccountingPeriodService periodService;
    private final AuditLogService auditLogService;
    private ExpenseAccountingRecordRepository accountingRecordRepository;
    private ExpenseReimbursementAllocationRepository reimbursementAllocationRepository;

    public ExpenseClaimService(ExpenseClaimRepository claimRepository,
                               ExpenseClaimLineRepository lineRepository,
                               ExpenseCategoryRepository categoryRepository,
                               EmployeeRepository employeeRepository,
                               AccountingPeriodService periodService,
                               AuditLogService auditLogService) {
        this.claimRepository = claimRepository;
        this.lineRepository = lineRepository;
        this.categoryRepository = categoryRepository;
        this.employeeRepository = employeeRepository;
        this.periodService = periodService;
        this.auditLogService = auditLogService;
    }

    @Autowired(required = false)
    public void setAccountingRecordRepository(ExpenseAccountingRecordRepository accountingRecordRepository) {
        this.accountingRecordRepository = accountingRecordRepository;
    }

    @Autowired(required = false)
    public void setReimbursementAllocationRepository(ExpenseReimbursementAllocationRepository reimbursementAllocationRepository) {
        this.reimbursementAllocationRepository = reimbursementAllocationRepository;
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<ExpenseClaimResponse> search(UUID organizationId, UUID employeeId,
                                                        ExpenseClaimStatus status, LocalDate fromDate, LocalDate toDate,
                                                        int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)));
        Page<ExpenseClaim> claimPage = claimRepository.searchClaims(organizationId, employeeId, status, fromDate, toDate, pageable);
        Map<UUID, Employee> empMap = employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(Employee::getId, e -> e));
        Map<UUID, ExpenseCategory> catMap = categoryRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(ExpenseCategory::getId, c -> c));

        List<ExpenseClaim> claims = claimPage.getContent();
        List<ExpenseClaimResponse> content = mapClaimsBatch(organizationId, claims, empMap, catMap);

        return new PaginatedResponse<>(content, claimPage.getNumber(), claimPage.getSize(),
                claimPage.getTotalElements(), claimPage.getTotalPages(), claimPage.isLast());
    }

    @Transactional(readOnly = true)
    public List<ExpenseClaimResponse> listForEmployee(UUID organizationId, UUID employeeId) {
        Employee emp = employeeRepository.findByIdAndOrganizationId(employeeId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        Map<UUID, ExpenseCategory> catMap = categoryRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(ExpenseCategory::getId, c -> c));
        List<ExpenseClaim> claims = claimRepository.findByOrganizationIdAndEmployeeIdOrderByClaimDateDescCreatedAtDesc(organizationId, employeeId);
        return mapClaimsBatch(organizationId, claims, Map.of(emp.getId(), emp), catMap);
    }

    private List<ExpenseClaimResponse> mapClaimsBatch(UUID organizationId,
                                                      List<ExpenseClaim> claims,
                                                      Map<UUID, Employee> empMap,
                                                      Map<UUID, ExpenseCategory> catMap) {
        if (claims.isEmpty()) {
            return List.of();
        }
        List<UUID> claimIds = claims.stream().map(ExpenseClaim::getId).toList();
        Map<UUID, List<ExpenseClaimLine>> linesByClaim = lineRepository
                .findByOrganizationIdAndExpenseClaimIdInOrderByExpenseClaimIdAscDisplayOrderAsc(organizationId, claimIds)
                .stream()
                .collect(Collectors.groupingBy(ExpenseClaimLine::getExpenseClaimId));

        Map<UUID, BigDecimal> accruedByClaim = new HashMap<>();
        if (accountingRecordRepository != null) {
            for (ExpenseAccountingRecord rec : accountingRecordRepository.findByOrganizationIdAndExpenseClaimIdIn(organizationId, claimIds)) {
                if (rec.getAccountingStatus() == ExpenseAccountingStatus.POSTED) {
                    accruedByClaim.put(rec.getExpenseClaimId(), rec.getAccruedAmount());
                }
            }
        }
        Map<UUID, BigDecimal> paidByClaim = new HashMap<>();
        if (reimbursementAllocationRepository != null) {
            for (Object[] row : reimbursementAllocationRepository.sumEffectivePaidByClaimIds(organizationId, claimIds)) {
                paidByClaim.put((UUID) row[0], row[1] != null ? (BigDecimal) row[1] : BigDecimal.ZERO);
            }
        }

        return claims.stream()
                .map(c -> toResponseWithTotals(
                        c,
                        empMap.get(c.getEmployeeId()),
                        linesByClaim.getOrDefault(c.getId(), List.of()),
                        catMap,
                        accruedByClaim.getOrDefault(c.getId(), BigDecimal.ZERO),
                        paidByClaim.getOrDefault(c.getId(), BigDecimal.ZERO)))
                .toList();
    }

    @Transactional(readOnly = true)
    public ExpenseClaimResponse getById(UUID organizationId, UUID claimId) {
        ExpenseClaim claim = claimRepository.findByIdAndOrganizationId(claimId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));
        Employee emp = employeeRepository.findByIdAndOrganizationId(claim.getEmployeeId(), organizationId).orElse(null);
        Map<UUID, ExpenseCategory> catMap = categoryRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(ExpenseCategory::getId, c -> c));
        List<ExpenseClaimLine> lines = lineRepository.findByOrganizationIdAndExpenseClaimIdOrderByDisplayOrderAsc(organizationId, claimId);
        return toResponse(claim, emp, lines, catMap);
    }

    @Transactional
    public ExpenseClaimResponse createDraft(UUID organizationId, ExpenseClaimRequest request,
                                            UUID actorUserId, String actorEmail) {
        Employee emp = employeeRepository.findByIdAndOrganizationId(request.getEmployeeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        periodService.validatePeriodIsOpenForDate(organizationId, request.getClaimDate());
        UUID periodId = periodService.findPeriodIdForDate(organizationId, request.getClaimDate()).orElse(null);

        ExpenseClaim claim = new ExpenseClaim();
        claim.setOrganizationId(organizationId);
        claim.setEmployeeId(emp.getId());
        claim.setClaimNumber(generateClaimNumber(organizationId, request.getClaimDate()));
        claim.setClaimDate(request.getClaimDate());
        claim.setAccountingPeriodId(periodId);
        claim.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        claim.setStatus(ExpenseClaimStatus.DRAFT);
        claim.setCreatedBy(actorUserId);
        claim.setTotalAmount(BigDecimal.ZERO);

        ExpenseClaim saved = claimRepository.saveAndFlush(claim);

        Map<UUID, ExpenseCategory> catMap = new HashMap<>();
        List<ExpenseClaimLine> savedLines = validateAndSaveLines(organizationId, saved, emp.getId(), request.getLines(), catMap);

        BigDecimal total = savedLines.stream()
                .map(ExpenseClaimLine::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        saved.setTotalAmount(total);
        saved = claimRepository.save(saved);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EXPENSE_CLAIM_DRAFT_CREATED",
                "Created draft expense claim " + saved.getClaimNumber());
        return toResponse(saved, emp, savedLines, catMap);
    }

    @Transactional
    public ExpenseClaimResponse updateDraft(UUID organizationId, UUID claimId, ExpenseClaimRequest request,
                                            UUID actorUserId, String actorEmail) {
        ExpenseClaim claim = claimRepository.findByIdAndOrganizationIdForUpdate(claimId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));
        if (claim.getStatus() != ExpenseClaimStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT expense claims can be modified (current: " + claim.getStatus() + ")");
        }
        if (!claim.getEmployeeId().equals(request.getEmployeeId())) {
            throw new IllegalArgumentException("Cannot reassign an expense claim to another employee");
        }
        Employee emp = employeeRepository.findByIdAndOrganizationId(claim.getEmployeeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        periodService.validatePeriodIsOpenForDate(organizationId, request.getClaimDate());
        UUID periodId = periodService.findPeriodIdForDate(organizationId, request.getClaimDate()).orElse(null);

        claim.setClaimDate(request.getClaimDate());
        claim.setAccountingPeriodId(periodId);
        claim.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);

        lineRepository.deleteByOrganizationIdAndExpenseClaimId(organizationId, claim.getId());
        lineRepository.flush();

        Map<UUID, ExpenseCategory> catMap = new HashMap<>();
        List<ExpenseClaimLine> savedLines = validateAndSaveLines(organizationId, claim, emp.getId(), request.getLines(), catMap);

        BigDecimal total = savedLines.stream()
                .map(ExpenseClaimLine::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        claim.setTotalAmount(total);
        ExpenseClaim saved = claimRepository.save(claim);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EXPENSE_CLAIM_DRAFT_UPDATED",
                "Updated draft expense claim " + saved.getClaimNumber());
        return toResponse(saved, emp, savedLines, catMap);
    }

    @Transactional
    public ExpenseClaimResponse submitClaim(UUID organizationId, UUID claimId, UUID actorUserId, String actorEmail) {
        ExpenseClaim claim = claimRepository.findByIdAndOrganizationIdForUpdate(claimId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));
        if (claim.getStatus() != ExpenseClaimStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT expense claims can be submitted (current: " + claim.getStatus() + ")");
        }

        periodService.validatePeriodIsOpenForDate(organizationId, claim.getClaimDate());

        List<ExpenseClaimLine> lines = lineRepository.findByOrganizationIdAndExpenseClaimIdOrderByDisplayOrderAsc(organizationId, claimId);
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("Expense claim must have at least one line item before submission");
        }

        Employee emp = employeeRepository.findByIdAndOrganizationId(claim.getEmployeeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        Map<UUID, ExpenseCategory> catMap = new HashMap<>();
        validateLinesLimitsAndCategories(organizationId, claim.getId(), emp.getId(), lines, catMap);

        BigDecimal total = lines.stream().map(ExpenseClaimLine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        claim.setTotalAmount(total);
        claim.setStatus(ExpenseClaimStatus.SUBMITTED);
        claim.setSubmittedAt(OffsetDateTime.now());
        ExpenseClaim saved = claimRepository.save(claim);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EXPENSE_CLAIM_SUBMITTED",
                "Submitted expense claim " + saved.getClaimNumber());
        return toResponse(saved, emp, lines, catMap);
    }

    @Transactional
    public ExpenseClaimResponse approveClaim(UUID organizationId, UUID claimId, UUID actorUserId, String actorEmail) {
        ExpenseClaim claim = claimRepository.findByIdAndOrganizationIdForUpdate(claimId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));
        if (claim.getStatus() != ExpenseClaimStatus.SUBMITTED) {
            throw new IllegalStateException("Only SUBMITTED expense claims can be approved (current: " + claim.getStatus() + ")");
        }

        Employee emp = employeeRepository.findByIdAndOrganizationId(claim.getEmployeeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        if (actorUserId != null && actorUserId.equals(emp.getUserId())) {
            throw new IllegalArgumentException("Employees cannot approve their own expense claims");
        }

        periodService.validatePeriodIsOpenForDate(organizationId, claim.getClaimDate());

        claim.setStatus(ExpenseClaimStatus.APPROVED);
        claim.setApprovedBy(actorUserId);
        claim.setApprovedAt(OffsetDateTime.now());
        ExpenseClaim saved = claimRepository.save(claim);

        List<ExpenseClaimLine> lines = lineRepository.findByOrganizationIdAndExpenseClaimIdOrderByDisplayOrderAsc(organizationId, claimId);
        Map<UUID, ExpenseCategory> catMap = categoryRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(ExpenseCategory::getId, c -> c));

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EXPENSE_CLAIM_APPROVED",
                "Approved expense claim " + saved.getClaimNumber() + " (Amount: " + saved.getTotalAmount() + ")");
        return toResponse(saved, emp, lines, catMap);
    }

    @Transactional
    public ExpenseClaimResponse rejectClaim(UUID organizationId, UUID claimId, String reason,
                                            UUID actorUserId, String actorEmail) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Rejection reason is required");
        }
        ExpenseClaim claim = claimRepository.findByIdAndOrganizationIdForUpdate(claimId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));
        if (claim.getStatus() != ExpenseClaimStatus.SUBMITTED) {
            throw new IllegalStateException("Only SUBMITTED expense claims can be rejected (current: " + claim.getStatus() + ")");
        }

        Employee emp = employeeRepository.findByIdAndOrganizationId(claim.getEmployeeId(), organizationId).orElse(null);

        claim.setStatus(ExpenseClaimStatus.REJECTED);
        claim.setRejectedBy(actorUserId);
        claim.setRejectedAt(OffsetDateTime.now());
        claim.setRejectionReason(reason.trim());
        ExpenseClaim saved = claimRepository.save(claim);

        List<ExpenseClaimLine> lines = lineRepository.findByOrganizationIdAndExpenseClaimIdOrderByDisplayOrderAsc(organizationId, claimId);
        Map<UUID, ExpenseCategory> catMap = categoryRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(ExpenseCategory::getId, c -> c));

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EXPENSE_CLAIM_REJECTED",
                "Rejected expense claim " + saved.getClaimNumber() + " (Reason: " + reason.trim() + ")");
        return toResponse(saved, emp, lines, catMap);
    }

    @Transactional
    public ExpenseClaimResponse cancelClaim(UUID organizationId, UUID claimId, String reason,
                                            UUID actorUserId, String actorEmail) {
        ExpenseClaim claim = claimRepository.findByIdAndOrganizationIdForUpdate(claimId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));
        if (claim.getStatus() != ExpenseClaimStatus.DRAFT && claim.getStatus() != ExpenseClaimStatus.SUBMITTED) {
            throw new IllegalStateException("Only DRAFT or SUBMITTED expense claims can be cancelled (current: " + claim.getStatus() + ")");
        }
        if (accountingRecordRepository != null
                && accountingRecordRepository.existsByOrganizationIdAndExpenseClaimId(organizationId, claimId)) {
            throw new IllegalStateException("Cannot cancel an expense claim that has an accounting record");
        }

        Employee emp = employeeRepository.findByIdAndOrganizationId(claim.getEmployeeId(), organizationId).orElse(null);

        claim.setStatus(ExpenseClaimStatus.CANCELLED);
        claim.setCancelledBy(actorUserId);
        claim.setCancelledAt(OffsetDateTime.now());
        claim.setCancellationReason(reason != null && !reason.isBlank() ? reason.trim() : null);
        ExpenseClaim saved = claimRepository.save(claim);

        List<ExpenseClaimLine> lines = lineRepository.findByOrganizationIdAndExpenseClaimIdOrderByDisplayOrderAsc(organizationId, claimId);
        Map<UUID, ExpenseCategory> catMap = categoryRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(ExpenseCategory::getId, c -> c));

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EXPENSE_CLAIM_CANCELLED",
                "Cancelled expense claim " + saved.getClaimNumber());
        return toResponse(saved, emp, lines, catMap);
    }

    private List<ExpenseClaimLine> validateAndSaveLines(UUID orgId, ExpenseClaim claim, UUID empId,
                                                        List<ExpenseClaimLineRequest> reqLines,
                                                        Map<UUID, ExpenseCategory> catMap) {
        if (reqLines == null || reqLines.isEmpty()) {
            throw new IllegalArgumentException("At least one expense claim line is required");
        }
        List<ExpenseClaimLine> built = new ArrayList<>();
        int idx = 1;
        for (ExpenseClaimLineRequest lr : reqLines) {
            BigDecimal amt = lr.getAmount() != null ? lr.getAmount().setScale(4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
            if (amt.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Line " + idx + ": amount must be positive");
            }
            BigDecimal gstAmt = lr.getGstAmount() != null ? lr.getGstAmount().setScale(4, RoundingMode.HALF_UP) : null;
            if (gstAmt != null && (gstAmt.compareTo(BigDecimal.ZERO) < 0 || gstAmt.compareTo(amt) > 0)) {
                throw new IllegalArgumentException("Line " + idx + ": GST amount must be between 0 and line amount");
            }

            ExpenseCategory cat = catMap.computeIfAbsent(lr.getExpenseCategoryId(), id ->
                    categoryRepository.findByIdAndOrganizationId(id, orgId)
                            .orElseThrow(() -> new IllegalArgumentException("Expense category not found")));
            if (!cat.isActive()) {
                throw new IllegalArgumentException("Expense category " + cat.getCode() + " is inactive");
            }

            ExpenseClaimLine line = new ExpenseClaimLine();
            line.setOrganizationId(orgId);
            line.setExpenseClaimId(claim.getId());
            line.setExpenseCategoryId(cat.getId());
            line.setGlAccountId(cat.getGlAccountId());
            line.setExpenseDate(lr.getExpenseDate());
            line.setMerchantName(lr.getMerchantName() != null ? lr.getMerchantName().trim() : null);
            line.setDescription(lr.getDescription() != null ? lr.getDescription().trim() : null);
            line.setAmount(amt);
            line.setVendorGstin(lr.getVendorGstin() != null ? lr.getVendorGstin().trim().toUpperCase() : null);
            line.setGstAmount(gstAmt);
            line.setInvoiceReference(lr.getInvoiceReference() != null ? lr.getInvoiceReference().trim() : null);
            line.setDisplayOrder(idx++);
            built.add(line);
        }

        validateLinesLimitsAndCategories(orgId, claim.getId(), empId, built, catMap);
        return lineRepository.saveAll(built);
    }

    private void validateLinesLimitsAndCategories(UUID orgId, UUID claimId, UUID empId,
                                                  List<ExpenseClaimLine> lines,
                                                  Map<UUID, ExpenseCategory> catMap) {
        Map<UUID, BigDecimal> claimSpendByCat = new HashMap<>();
        Map<String, BigDecimal> monthSpendByCatMonth = new HashMap<>();

        for (ExpenseClaimLine line : lines) {
            ExpenseCategory cat = catMap.computeIfAbsent(line.getExpenseCategoryId(), id ->
                    categoryRepository.findByIdAndOrganizationId(id, orgId)
                            .orElseThrow(() -> new IllegalArgumentException("Expense category not found")));
            if (!cat.isActive()) {
                throw new IllegalArgumentException("Expense category " + cat.getCode() + " is inactive");
            }
            claimSpendByCat.merge(cat.getId(), line.getAmount(), BigDecimal::add);

            YearMonth ym = YearMonth.from(line.getExpenseDate());
            String key = cat.getId() + ":" + ym;
            monthSpendByCatMonth.merge(key, line.getAmount(), BigDecimal::add);
        }

        for (Map.Entry<UUID, BigDecimal> e : claimSpendByCat.entrySet()) {
            ExpenseCategory cat = catMap.get(e.getKey());
            if (cat.getPerClaimLimit() != null && e.getValue().compareTo(cat.getPerClaimLimit()) > 0) {
                throw new IllegalArgumentException(
                        "Expense category " + cat.getCode() + " total (" + e.getValue()
                                + ") exceeds per-claim limit (" + cat.getPerClaimLimit() + ")");
            }
        }

        for (Map.Entry<String, BigDecimal> e : monthSpendByCatMonth.entrySet()) {
            String[] parts = e.getKey().split(":");
            UUID catId = UUID.fromString(parts[0]);
            YearMonth ym = YearMonth.parse(parts[1]);
            ExpenseCategory cat = catMap.get(catId);
            if (cat.getMonthlyLimit() != null) {
                BigDecimal existing = lineRepository.sumEmployeeCategorySpendInPeriodExcludingClaim(
                        orgId, empId, catId, ym.atDay(1), ym.atEndOfMonth(), claimId);
                BigDecimal combined = existing.add(e.getValue());
                if (combined.compareTo(cat.getMonthlyLimit()) > 0) {
                    throw new IllegalArgumentException(
                            "Expense category " + cat.getCode() + " monthly spend (" + combined
                                    + ") exceeds monthly employee limit (" + cat.getMonthlyLimit() + ") for " + ym);
                }
            }
        }
    }

    private String generateClaimNumber(UUID orgId, LocalDate claimDate) {
        long seq = claimRepository.countByOrganizationId(orgId) + 1;
        return String.format("EXP-%d%02d-%04d-%s",
                claimDate.getYear(), claimDate.getMonthValue(), seq,
                UUID.randomUUID().toString().substring(0, 4).toUpperCase());
    }

    private ExpenseClaimResponse toResponse(ExpenseClaim c, Employee emp,
                                            List<ExpenseClaimLine> lines,
                                            Map<UUID, ExpenseCategory> catMap) {
        ExpenseClaimResponse r = new ExpenseClaimResponse();
        r.setId(c.getId());
        r.setOrganizationId(c.getOrganizationId());
        r.setEmployeeId(c.getEmployeeId());
        r.setEmployeeCode(emp != null ? emp.getEmployeeCode() : null);
        r.setEmployeeName(emp != null ? emp.getFirstName() + " " + emp.getLastName() : null);
        r.setClaimNumber(c.getClaimNumber());
        r.setClaimDate(c.getClaimDate());
        r.setAccountingPeriodId(c.getAccountingPeriodId());
        r.setDescription(c.getDescription());
        r.setTotalAmount(c.getTotalAmount());
        r.setStatus(c.getStatus());
        r.setSubmittedAt(c.getSubmittedAt());
        r.setApprovedBy(c.getApprovedBy());
        r.setApprovedAt(c.getApprovedAt());
        r.setRejectedBy(c.getRejectedBy());
        r.setRejectedAt(c.getRejectedAt());
        r.setRejectionReason(c.getRejectionReason());
        r.setCancelledBy(c.getCancelledBy());
        r.setCancelledAt(c.getCancelledAt());
        r.setCancellationReason(c.getCancellationReason());
        r.setAccruedAt(c.getAccruedAt());

        BigDecimal accrued = BigDecimal.ZERO;
        if (accountingRecordRepository != null) {
            Optional<ExpenseAccountingRecord> recOpt = accountingRecordRepository.findByOrganizationIdAndExpenseClaimId(c.getOrganizationId(), c.getId());
            if (recOpt.isPresent() && recOpt.get().getAccountingStatus() == ExpenseAccountingStatus.POSTED) {
                accrued = recOpt.get().getAccruedAmount();
            }
        }
        BigDecimal paid = reimbursementAllocationRepository != null
                ? reimbursementAllocationRepository.sumEffectivePaidByClaim(c.getOrganizationId(), c.getId())
                : BigDecimal.ZERO;
        if (paid == null) paid = BigDecimal.ZERO;
        return toResponseWithTotals(c, emp, lines, catMap, accrued, paid);
    }

    private ExpenseClaimResponse toResponseWithTotals(ExpenseClaim c, Employee emp,
                                                      List<ExpenseClaimLine> lines,
                                                      Map<UUID, ExpenseCategory> catMap,
                                                      BigDecimal accrued,
                                                      BigDecimal paid) {
        ExpenseClaimResponse r = new ExpenseClaimResponse();
        r.setId(c.getId());
        r.setOrganizationId(c.getOrganizationId());
        r.setEmployeeId(c.getEmployeeId());
        r.setEmployeeCode(emp != null ? emp.getEmployeeCode() : null);
        r.setEmployeeName(emp != null ? emp.getFirstName() + " " + emp.getLastName() : null);
        r.setClaimNumber(c.getClaimNumber());
        r.setClaimDate(c.getClaimDate());
        r.setAccountingPeriodId(c.getAccountingPeriodId());
        r.setDescription(c.getDescription());
        r.setTotalAmount(c.getTotalAmount());
        r.setStatus(c.getStatus());
        r.setSubmittedAt(c.getSubmittedAt());
        r.setApprovedBy(c.getApprovedBy());
        r.setApprovedAt(c.getApprovedAt());
        r.setRejectedBy(c.getRejectedBy());
        r.setRejectedAt(c.getRejectedAt());
        r.setRejectionReason(c.getRejectionReason());
        r.setCancelledBy(c.getCancelledBy());
        r.setCancelledAt(c.getCancelledAt());
        r.setCancellationReason(c.getCancellationReason());
        r.setAccruedAt(c.getAccruedAt());

        BigDecimal safeAccrued = accrued != null ? accrued : BigDecimal.ZERO;
        BigDecimal safePaid = paid != null ? paid : BigDecimal.ZERO;
        BigDecimal outstanding = safeAccrued.subtract(safePaid).max(BigDecimal.ZERO);
        r.setAccruedAmount(safeAccrued);
        r.setPaidAmount(safePaid);
        r.setOutstandingAmount(outstanding);

        r.setVersion(c.getVersion());
        r.setCreatedAt(c.getCreatedAt());
        r.setUpdatedAt(c.getUpdatedAt());
        r.setLines(lines.stream().map(l -> {
            ExpenseCategory cat = catMap.get(l.getExpenseCategoryId());
            ExpenseClaimLineResponse lr = new ExpenseClaimLineResponse();
            lr.setId(l.getId());
            lr.setExpenseCategoryId(l.getExpenseCategoryId());
            lr.setCategoryCode(cat != null ? cat.getCode() : null);
            lr.setCategoryName(cat != null ? cat.getName() : null);
            lr.setGlAccountId(l.getGlAccountId());
            lr.setExpenseDate(l.getExpenseDate());
            lr.setMerchantName(l.getMerchantName());
            lr.setDescription(l.getDescription());
            lr.setAmount(l.getAmount());
            lr.setVendorGstin(l.getVendorGstin());
            lr.setGstAmount(l.getGstAmount());
            lr.setInvoiceReference(l.getInvoiceReference());
            lr.setDisplayOrder(l.getDisplayOrder());
            return lr;
        }).toList());
        return r;
    }
}
