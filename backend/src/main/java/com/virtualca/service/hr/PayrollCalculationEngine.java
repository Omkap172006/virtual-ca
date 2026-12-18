package com.virtualca.service.hr;

import com.virtualca.model.hr.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Deterministic BigDecimal payroll calculation engine with calendar-day proration
 * across effective-dated salary assignment snapshots.
 * Rounding policy: scale 2, RoundingMode.HALF_UP per component segment.
 */
@Component
public class PayrollCalculationEngine {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public record EligibilityWindow(LocalDate start, LocalDate end, int eligibleDays, int totalPeriodDays) {}

    public record AssignmentWithLines(EmployeeSalaryAssignment assignment, List<EmployeeSalaryAssignmentLine> lines) {}

    public record CalculatedEmployeeResult(
            boolean success,
            String errorMessage,
            UUID primaryAssignmentId,
            UUID salaryStructureId,
            String structureCode,
            int eligibleDays,
            int totalPeriodDays,
            BigDecimal totalEarnings,
            BigDecimal totalDeductions,
            BigDecimal totalEmployerContributions,
            BigDecimal netPayable,
            BigDecimal taxableEarnings,
            List<PayrollRunItemLine> lines
    ) {}

    public Optional<EligibilityWindow> computeEligibilityWindow(Employee emp, LocalDate periodStart, LocalDate periodEnd) {
        if (emp.getJoiningDate() == null || emp.getJoiningDate().isAfter(periodEnd)) {
            return Optional.empty();
        }
        if (emp.getEmploymentStatus() == EmploymentStatus.EXITED) {
            if (emp.getExitDate() == null || emp.getExitDate().isBefore(periodStart)) {
                return Optional.empty();
            }
        }
        LocalDate eligStart = emp.getJoiningDate().isAfter(periodStart) ? emp.getJoiningDate() : periodStart;
        LocalDate eligEnd = (emp.getExitDate() != null && emp.getExitDate().isBefore(periodEnd))
                ? emp.getExitDate()
                : periodEnd;
        if (eligEnd.isBefore(eligStart)) {
            return Optional.empty();
        }
        int totalPeriodDays = (int) (ChronoUnit.DAYS.between(periodStart, periodEnd) + 1);
        int eligibleDays = (int) (ChronoUnit.DAYS.between(eligStart, eligEnd) + 1);
        return Optional.of(new EligibilityWindow(eligStart, eligEnd, eligibleDays, totalPeriodDays));
    }

    public CalculatedEmployeeResult calculateEmployee(Employee emp,
                                                    EligibilityWindow window,
                                                    List<AssignmentWithLines> assignments) {
        if (assignments == null || assignments.isEmpty()) {
            return failed(window, "No active salary assignment covers the payroll period");
        }

        // Filter and sort assignments intersecting [window.start, window.end]
        List<AssignmentWithLines> intersecting = assignments.stream()
                .filter(a -> a.assignment().getStatus() != SalaryAssignmentStatus.CANCELLED)
                .filter(a -> {
                    LocalDate s = a.assignment().getEffectiveFrom();
                    LocalDate e = a.assignment().getEffectiveTo();
                    return !s.isAfter(window.end()) && (e == null || !e.isBefore(window.start()));
                })
                .sorted(Comparator.comparing(a -> a.assignment().getEffectiveFrom()))
                .toList();

        if (intersecting.isEmpty()) {
            return failed(window, "No salary assignment covers eligible dates " + window.start() + " to " + window.end());
        }

        // Verify contiguous non-overlapping coverage from window.start to window.end
        LocalDate cursor = window.start();
        List<SegmentPlan> segments = new ArrayList<>();
        for (AssignmentWithLines awl : intersecting) {
            LocalDate aStart = awl.assignment().getEffectiveFrom();
            LocalDate aEnd = awl.assignment().getEffectiveTo();
            LocalDate segStart = aStart.isAfter(window.start()) ? aStart : window.start();
            LocalDate segEnd = (aEnd != null && aEnd.isBefore(window.end())) ? aEnd : window.end();

            if (segStart.isAfter(cursor)) {
                return failed(window, "Missing salary assignment coverage between " + cursor + " and " + segStart.minusDays(1));
            }
            if (segStart.isBefore(cursor)) {
                return failed(window, "Overlapping salary assignments detected starting " + segStart);
            }
            int segDays = (int) (ChronoUnit.DAYS.between(segStart, segEnd) + 1);
            segments.add(new SegmentPlan(awl, segStart, segEnd, segDays));
            cursor = segEnd.plusDays(1);
        }

        if (!cursor.isAfter(window.end())) {
            return failed(window, "Missing salary assignment coverage from " + cursor + " to " + window.end());
        }

        List<PayrollRunItemLine> calculatedLines = new ArrayList<>();
        BigDecimal totalEarnings = BigDecimal.ZERO;
        BigDecimal totalDeductions = BigDecimal.ZERO;
        BigDecimal totalEmployerContrib = BigDecimal.ZERO;
        BigDecimal taxableEarnings = BigDecimal.ZERO;

        for (SegmentPlan seg : segments) {
            List<EmployeeSalaryAssignmentLine> lines = seg.awl().lines();
            if (lines == null || lines.isEmpty()) {
                return failed(window, "Salary assignment " + seg.awl().assignment().getStructureCodeSnapshot() + " has no lines");
            }

            // First pass: calculate FIXED EARNING components & identify prorated BASIC
            BigDecimal proratedBasic = null;
            boolean hasPercentComponent = false;
            Map<UUID, BigDecimal> fixedAmounts = new HashMap<>();

            for (EmployeeSalaryAssignmentLine line : lines) {
                if (line.getCalculationMethod() == SalaryCalculationMethod.PERCENT_OF_BASIC) {
                    hasPercentComponent = true;
                    if (line.getPercentage() == null
                            || line.getPercentage().compareTo(BigDecimal.ZERO) < 0
                            || line.getPercentage().compareTo(HUNDRED) > 0) {
                        return failed(window, "Invalid percentage on component " + line.getComponentCode());
                    }
                    if ("BASIC".equalsIgnoreCase(line.getComponentCode())) {
                        return failed(window, "BASIC component cannot use PERCENT_OF_BASIC calculation method");
                    }
                } else {
                    if (line.getAmount() == null || line.getAmount().compareTo(BigDecimal.ZERO) < 0) {
                        return failed(window, "Invalid fixed amount on component " + line.getComponentCode());
                    }
                    BigDecimal prorated = prorate(line.getAmount(), seg.days(), window.totalPeriodDays());
                    fixedAmounts.put(line.getId(), prorated);
                    if (line.getCategory() == SalaryComponentCategory.EARNING
                            && "BASIC".equalsIgnoreCase(line.getComponentCode())) {
                        proratedBasic = proratedBasic == null ? prorated : proratedBasic.add(prorated);
                    }
                }
            }

            if (hasPercentComponent && proratedBasic == null) {
                return failed(window, "Missing BASIC earning component required for PERCENT_OF_BASIC calculation");
            }

            for (EmployeeSalaryAssignmentLine line : lines) {
                BigDecimal calcAmt;
                if (line.getCalculationMethod() == SalaryCalculationMethod.FIXED) {
                    calcAmt = fixedAmounts.get(line.getId());
                } else {
                    calcAmt = proratedBasic.multiply(line.getPercentage(), MathContext.DECIMAL128)
                            .divide(HUNDRED, 2, RoundingMode.HALF_UP);
                }

                PayrollRunItemLine out = new PayrollRunItemLine();
                out.setOrganizationId(emp.getOrganizationId());
                out.setAssignmentId(seg.awl().assignment().getId());
                out.setSegmentStart(seg.start());
                out.setSegmentEnd(seg.end());
                out.setSegmentDays(seg.days());
                out.setSalaryComponentId(line.getSalaryComponentId());
                out.setComponentCode(line.getComponentCode());
                out.setComponentName(line.getComponentName());
                out.setCategory(line.getCategory());
                out.setCalculationMethod(line.getCalculationMethod());
                out.setTaxable(line.isTaxable());
                out.setConfiguredAmount(line.getAmount());
                out.setConfiguredPercentage(line.getPercentage());
                out.setCalculatedAmount(calcAmt);
                out.setGlAccountId(line.getGlAccountId());
                out.setDisplayOrder(line.getDisplayOrder());
                calculatedLines.add(out);

                switch (line.getCategory()) {
                    case EARNING -> {
                        totalEarnings = totalEarnings.add(calcAmt);
                        if (line.isTaxable()) {
                            taxableEarnings = taxableEarnings.add(calcAmt);
                        }
                    }
                    case DEDUCTION -> totalDeductions = totalDeductions.add(calcAmt);
                    case EMPLOYER_CONTRIBUTION -> totalEmployerContrib = totalEmployerContrib.add(calcAmt);
                }
            }
        }

        BigDecimal netPayable = totalEarnings.subtract(totalDeductions);
        EmployeeSalaryAssignment primary = intersecting.get(intersecting.size() - 1).assignment();

        return new CalculatedEmployeeResult(
                true,
                null,
                primary.getId(),
                primary.getSalaryStructureId(),
                primary.getStructureCodeSnapshot(),
                window.eligibleDays(),
                window.totalPeriodDays(),
                totalEarnings,
                totalDeductions,
                totalEmployerContrib,
                netPayable,
                taxableEarnings,
                calculatedLines
        );
    }

    private static BigDecimal prorate(BigDecimal monthlyAmount, int segmentDays, int totalPeriodDays) {
        if (segmentDays == totalPeriodDays) {
            return monthlyAmount.setScale(2, RoundingMode.HALF_UP);
        }
        return monthlyAmount.multiply(BigDecimal.valueOf(segmentDays), MathContext.DECIMAL128)
                .divide(BigDecimal.valueOf(totalPeriodDays), 2, RoundingMode.HALF_UP);
    }

    private static CalculatedEmployeeResult failed(EligibilityWindow window, String error) {
        return new CalculatedEmployeeResult(
                false, error, null, null, null,
                window.eligibleDays(), window.totalPeriodDays(),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                List.of()
        );
    }

    private record SegmentPlan(AssignmentWithLines awl, LocalDate start, LocalDate end, int days) {}
}
