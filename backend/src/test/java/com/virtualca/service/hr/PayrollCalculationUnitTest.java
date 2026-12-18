package com.virtualca.service.hr;

import com.virtualca.model.hr.*;
import com.virtualca.service.hr.PayrollCalculationEngine.AssignmentWithLines;
import com.virtualca.service.hr.PayrollCalculationEngine.CalculatedEmployeeResult;
import com.virtualca.service.hr.PayrollCalculationEngine.EligibilityWindow;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PayrollCalculationUnitTest {

    private final PayrollCalculationEngine engine = new PayrollCalculationEngine();
    private final UUID orgId = UUID.randomUUID();

    @Test
    void singleAssignment_computesEarningsDeductionsEmployerContribAndNetPayable() {
        Employee emp = employee(LocalDate.of(2026, 4, 1), null, EmploymentStatus.ACTIVE);
        EligibilityWindow win = engine.computeEligibilityWindow(emp, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30)).orElseThrow();
        assertEquals(30, win.eligibleDays());

        AssignmentWithLines awl = assignment(
                LocalDate.of(2026, 4, 1), null,
                List.of(
                        fixedLine("BASIC", SalaryComponentCategory.EARNING, "40000.00", true, 1),
                        pctLine("HRA", SalaryComponentCategory.EARNING, "40.00", true, 2),
                        pctLine("PF_EE", SalaryComponentCategory.DEDUCTION, "12.00", false, 3),
                        pctLine("PF_ER", SalaryComponentCategory.EMPLOYER_CONTRIBUTION, "12.00", false, 4)
                )
        );

        CalculatedEmployeeResult res = engine.calculateEmployee(emp, win, List.of(awl));
        assertTrue(res.success());
        assertEquals(0, new BigDecimal("56000.00").compareTo(res.totalEarnings()));
        assertEquals(0, new BigDecimal("4800.00").compareTo(res.totalDeductions()));
        assertEquals(0, new BigDecimal("4800.00").compareTo(res.totalEmployerContributions()));
        // Employer contribution is NOT deducted from net payable
        assertEquals(0, new BigDecimal("51200.00").compareTo(res.netPayable()));
        assertEquals(0, new BigDecimal("56000.00").compareTo(res.taxableEarnings()));
    }

    @Test
    void midMonthSalaryRevision_proratesCalendarDaysAcrossSegments() {
        Employee emp = employee(LocalDate.of(2026, 1, 1), null, EmploymentStatus.ACTIVE);
        EligibilityWindow win = engine.computeEligibilityWindow(emp, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30)).orElseThrow();

        AssignmentWithLines seg1 = assignment(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 4, 15),
                List.of(
                        fixedLine("BASIC", SalaryComponentCategory.EARNING, "30000.00", true, 1),
                        pctLine("HRA", SalaryComponentCategory.EARNING, "50.00", true, 2)
                )
        );
        AssignmentWithLines seg2 = assignment(
                LocalDate.of(2026, 4, 16), null,
                List.of(
                        fixedLine("BASIC", SalaryComponentCategory.EARNING, "60000.00", true, 1),
                        pctLine("HRA", SalaryComponentCategory.EARNING, "50.00", true, 2)
                )
        );

        CalculatedEmployeeResult res = engine.calculateEmployee(emp, win, List.of(seg1, seg2));
        assertTrue(res.success());
        // Seg 1 (15/30): BASIC 15000 + HRA 7500 = 22500
        // Seg 2 (15/30): BASIC 30000 + HRA 15000 = 45000
        // Total = 67500.00
        assertEquals(0, new BigDecimal("67500.00").compareTo(res.totalEarnings()));
        assertEquals(4, res.lines().size());
    }

    @Test
    void joiningAndExitDates_prorateAndExcludeIneligibleEmployees() {
        Employee futureJoiner = employee(LocalDate.of(2026, 5, 1), null, EmploymentStatus.ACTIVE);
        assertTrue(engine.computeEligibilityWindow(futureJoiner, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30)).isEmpty());

        Employee pastExit = employee(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), EmploymentStatus.EXITED);
        assertTrue(engine.computeEligibilityWindow(pastExit, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30)).isEmpty());

        Employee midJoiner = employee(LocalDate.of(2026, 4, 16), null, EmploymentStatus.ACTIVE);
        Optional<EligibilityWindow> winOpt = engine.computeEligibilityWindow(midJoiner, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30));
        assertTrue(winOpt.isPresent());
        assertEquals(15, winOpt.get().eligibleDays());
        assertEquals(30, winOpt.get().totalPeriodDays());
    }

    @Test
    void missingBasicOrCoverageGap_returnsFailedCalculationWithClearError() {
        Employee emp = employee(LocalDate.of(2026, 4, 1), null, EmploymentStatus.ACTIVE);
        EligibilityWindow win = engine.computeEligibilityWindow(emp, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30)).orElseThrow();

        AssignmentWithLines noBasic = assignment(
                LocalDate.of(2026, 4, 1), null,
                List.of(pctLine("HRA", SalaryComponentCategory.EARNING, "40.00", true, 1))
        );
        CalculatedEmployeeResult res1 = engine.calculateEmployee(emp, win, List.of(noBasic));
        assertFalse(res1.success());
        assertTrue(res1.errorMessage().contains("Missing BASIC"));

        // Gap: assignment starts Apr 10 instead of Apr 1
        AssignmentWithLines gap = assignment(
                LocalDate.of(2026, 4, 10), null,
                List.of(fixedLine("BASIC", SalaryComponentCategory.EARNING, "30000.00", true, 1))
        );
        CalculatedEmployeeResult res2 = engine.calculateEmployee(emp, win, List.of(gap));
        assertFalse(res2.success());
        assertTrue(res2.errorMessage().contains("Missing salary assignment coverage"));
    }

    private Employee employee(LocalDate joining, LocalDate exit, EmploymentStatus status) {
        Employee e = new Employee();
        e.setId(UUID.randomUUID());
        e.setOrganizationId(orgId);
        e.setEmployeeCode("EMP-T1");
        e.setFirstName("Test");
        e.setLastName("User");
        e.setJoiningDate(joining);
        e.setExitDate(exit);
        e.setEmploymentStatus(status);
        return e;
    }

    private AssignmentWithLines assignment(LocalDate from, LocalDate to, List<EmployeeSalaryAssignmentLine> lines) {
        EmployeeSalaryAssignment a = new EmployeeSalaryAssignment();
        a.setId(UUID.randomUUID());
        a.setOrganizationId(orgId);
        a.setSalaryStructureId(UUID.randomUUID());
        a.setStructureCodeSnapshot("STD");
        a.setStructureNameSnapshot("Standard");
        a.setEffectiveFrom(from);
        a.setEffectiveTo(to);
        a.setStatus(SalaryAssignmentStatus.ACTIVE);
        return new AssignmentWithLines(a, lines);
    }

    private EmployeeSalaryAssignmentLine fixedLine(String code, SalaryComponentCategory cat, String amt, boolean taxable, int order) {
        EmployeeSalaryAssignmentLine l = new EmployeeSalaryAssignmentLine();
        l.setId(UUID.randomUUID());
        l.setOrganizationId(orgId);
        l.setSalaryComponentId(UUID.randomUUID());
        l.setComponentCode(code);
        l.setComponentName(code);
        l.setCategory(cat);
        l.setCalculationMethod(SalaryCalculationMethod.FIXED);
        l.setAmount(new BigDecimal(amt));
        l.setTaxable(taxable);
        l.setDisplayOrder(order);
        return l;
    }

    private EmployeeSalaryAssignmentLine pctLine(String code, SalaryComponentCategory cat, String pct, boolean taxable, int order) {
        EmployeeSalaryAssignmentLine l = new EmployeeSalaryAssignmentLine();
        l.setId(UUID.randomUUID());
        l.setOrganizationId(orgId);
        l.setSalaryComponentId(UUID.randomUUID());
        l.setComponentCode(code);
        l.setComponentName(code);
        l.setCategory(cat);
        l.setCalculationMethod(SalaryCalculationMethod.PERCENT_OF_BASIC);
        l.setPercentage(new BigDecimal(pct));
        l.setTaxable(taxable);
        l.setDisplayOrder(order);
        return l;
    }
}
