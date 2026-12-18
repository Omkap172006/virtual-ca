package com.virtualca.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.accounting.JournalEntryLine;
import com.virtualca.model.accounting.NormalBalance;
import com.virtualca.model.hr.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.JournalEntryLineRepository;
import com.virtualca.repository.accounting.JournalEntryRepository;
import com.virtualca.repository.hr.AttendanceRecordRepository;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.hr.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class V42PayrollAttendancePostgresIntegrationTest {

    @DynamicPropertySource
    static void postgresProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("TEST_POSTGRES_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv("TEST_POSTGRES_PASSWORD"));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider tokenProvider;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private OrganizationMemberRepository memberRepository;
    @Autowired private EmployeeService employeeService;
    @Autowired private SalaryComponentService componentService;
    @Autowired private SalaryStructureService structureService;
    @Autowired private EmployeeSalaryAssignmentService assignmentService;
    @Autowired private PayrollPeriodService periodService;
    @Autowired private PayrollRunService runService;
    @Autowired private AttendanceService attendanceService;
    @Autowired private AttendanceCorrectionService correctionService;
    @Autowired private PayrollAttendanceLopService lopService;
    @Autowired private PayrollAccountingService payrollAccountingService;
    @Autowired private ChartOfAccountRepository coaRepository;
    @Autowired private JournalEntryRepository journalEntryRepository;
    @Autowired private JournalEntryLineRepository journalEntryLineRepository;
    @Autowired private AttendanceRecordRepository attendanceRepository;

    private record Fixture(UUID orgId, UUID otherOrgId, UUID ownerId, String ownerEmail,
                           UUID empId, String ownerToken, String memberToken) {}

    private Fixture createFixture() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User owner = new User();
        owner.setEmail("s15f-own-" + s + "@example.com");
        owner.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        owner.setFullName("S15F Owner");
        owner = userRepository.save(owner);

        User member = new User();
        member.setEmail("s15f-mem-" + s + "@example.com");
        member.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        member.setFullName("S15F Member");
        member = userRepository.save(member);

        Organization org = organizationRepository.save(Organization.builder()
                .businessName("S15F Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder()
                .businessName("S15F Other " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

        OrganizationMember om = new OrganizationMember();
        om.setOrganizationId(org.getId()); om.setUserId(owner.getId()); om.setRole("OWNER");
        memberRepository.save(om);

        OrganizationMember mm = new OrganizationMember();
        mm.setOrganizationId(org.getId()); mm.setUserId(member.getId()); mm.setRole("MEMBER");
        memberRepository.save(mm);

        EmployeeRequest er = new EmployeeRequest();
        er.setEmployeeCode("F-" + s);
        er.setFirstName("Neha");
        er.setLastName("Verma");
        er.setWorkEmail(member.getEmail());
        er.setPhone("9876543210");
        er.setUserId(member.getId());
        er.setJoiningDate(LocalDate.of(2026, 1, 1));
        er.setEmploymentStatus(EmploymentStatus.ACTIVE);
        er.setEmploymentType(EmploymentType.FULL_TIME);
        EmployeeResponse emp = employeeService.createEmployee(org.getId(), er, owner.getId(), owner.getEmail());

        return new Fixture(org.getId(), otherOrg.getId(), owner.getId(), owner.getEmail(), emp.getId(),
                tokenProvider.generateToken(owner.getId(), owner.getEmail()),
                tokenProvider.generateToken(member.getId(), member.getEmail()));
    }

    @Test
    void finalizedRunLocksAttendanceSealsSnapshotAndBlocksPostFinalizationEdits() {
        Fixture f = createFixture();
        String suf = UUID.randomUUID().toString().substring(0, 5).toUpperCase();

        // Salary component, structure & assignment
        SalaryComponentRequest compReq = new SalaryComponentRequest();
        compReq.setCode("BASIC");
        compReq.setName("Basic Salary");
        compReq.setCategory(SalaryComponentCategory.EARNING);
        compReq.setCalculationMethod(SalaryCalculationMethod.FIXED);
        compReq.setTaxable(true);
        compReq.setActive(true);
        SalaryComponentResponse comp = componentService.createComponent(f.orgId(), compReq, f.ownerId(), f.ownerEmail());

        SalaryStructureLineRequest line = new SalaryStructureLineRequest();
        line.setSalaryComponentId(comp.getId());
        line.setCalculationMethod(SalaryCalculationMethod.FIXED);
        line.setAmount(new BigDecimal("30000.00"));
        line.setDisplayOrder(1);

        SalaryStructureRequest stReq = new SalaryStructureRequest();
        stReq.setCode("STD-" + suf);
        stReq.setName("Standard Structure");
        stReq.setActive(true);
        stReq.setLines(List.of(line));
        SalaryStructureResponse struct = structureService.createStructure(f.orgId(), stReq, f.ownerId(), f.ownerEmail());

        EmployeeSalaryAssignmentRequest aReq = new EmployeeSalaryAssignmentRequest();
        aReq.setSalaryStructureId(struct.getId());
        aReq.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        assignmentService.createAssignment(f.orgId(), f.empId(), aReq, f.ownerId(), f.ownerEmail());

        // Attendance in April 2026 (1 ABSENT inside period) and May 2026 (outside period)
        AttendanceRecordRequest aprilAbs = new AttendanceRecordRequest();
        aprilAbs.setEmployeeId(f.empId()); aprilAbs.setAttendanceDate(LocalDate.of(2026, 4, 10));
        aprilAbs.setStatus(AttendanceStatus.ABSENT);
        AttendanceRecordResponse aprilRec = attendanceService.create(f.orgId(), aprilAbs, f.ownerId(), f.ownerEmail());

        AttendanceRecordRequest mayRecReq = new AttendanceRecordRequest();
        mayRecReq.setEmployeeId(f.empId()); mayRecReq.setAttendanceDate(LocalDate.of(2026, 5, 5));
        mayRecReq.setStatus(AttendanceStatus.PRESENT);
        AttendanceRecordResponse mayRec = attendanceService.create(f.orgId(), mayRecReq, f.ownerId(), f.ownerEmail());

        // Enable LOP policy
        lopService.savePolicy(f.orgId(), Map.of("enabled", true, "deductAbsent", true, "missingAttendanceTreatment", "IGNORE"),
                f.ownerId(), f.ownerEmail());

        // Create April 2026 payroll period & run
        PayrollPeriodRequest pReq = new PayrollPeriodRequest();
        pReq.setPeriodName("Apr 2026 " + suf);
        pReq.setPayrollYear(2026);
        pReq.setPayrollMonth(4);
        pReq.setPeriodStart(LocalDate.of(2026, 4, 1));
        pReq.setPeriodEnd(LocalDate.of(2026, 4, 30));
        PayrollPeriodResponse period = periodService.createPeriod(f.orgId(), pReq, f.ownerId(), f.ownerEmail());

        PayrollRunResponse run = runService.createRun(f.orgId(), period.getId(), f.ownerId(), f.ownerEmail());
        runService.calculateRun(f.orgId(), run.getId(), false, f.ownerId(), f.ownerEmail());

        // Draft snapshot created with 1.00 LOP day = Rs. 1,000.00
        List<Map<String, Object>> draftSnaps = lopService.refreshSnapshotsForRun(f.orgId(), run.getId(), f.ownerId(), f.ownerEmail());
        assertEquals(1, draftSnaps.size());
        assertEquals(0, new BigDecimal("1.00").compareTo((BigDecimal) draftSnaps.get(0).get("lopDays")));
        assertEquals(0, new BigDecimal("1000.00").compareTo((BigDecimal) draftSnaps.get(0).get("lopAmount")));
        assertEquals(Boolean.FALSE, draftSnaps.get(0).get("locked"));

        // Submit, approve, finalize -> seals snapshot & locks ONLY April attendance
        runService.submitRun(f.orgId(), run.getId(), f.ownerId(), f.ownerEmail());
        runService.approveRun(f.orgId(), run.getId(), f.ownerId(), f.ownerEmail());
        runService.finalizeRun(f.orgId(), run.getId(), f.ownerId(), f.ownerEmail());

        AttendanceRecord lockedApril = attendanceRepository.findByIdAndOrganizationId(aprilRec.getId(), f.orgId()).orElseThrow();
        assertEquals(run.getId(), lockedApril.getPayrollRunId());

        AttendanceRecord unlockedMay = attendanceRepository.findByIdAndOrganizationId(mayRec.getId(), f.orgId()).orElseThrow();
        assertNull(unlockedMay.getPayrollRunId(), "Dates outside payroll period must NOT be locked");

        // Post-finalization correction blocked
        assertThrows(IllegalStateException.class, () ->
                correctionService.correctAttendance(f.orgId(), aprilRec.getId(), AttendanceStatus.PRESENT, null,
                        null, null, null, null, "Late correction attempt", false, f.ownerId(), f.ownerEmail()));

        // Refreshing finalized snapshot blocked
        assertThrows(IllegalStateException.class, () ->
                lopService.refreshSnapshotsForRun(f.orgId(), run.getId(), f.ownerId(), f.ownerEmail()));

        // Policy change afterward does NOT mutate sealed historical snapshot
        lopService.savePolicy(f.orgId(), Map.of("enabled", false), f.ownerId(), f.ownerEmail());
        List<Map<String, Object>> sealed = lopService.listSnapshotsForRun(f.orgId(), run.getId());
        assertEquals(Boolean.TRUE, sealed.get(0).get("locked"));
        assertEquals(0, new BigDecimal("1000.00").compareTo((BigDecimal) sealed.get(0).get("lopAmount")));
    }

    @Test
    void lopAppliesToActualPayrollItemRecalculationAndGlAccrual() {
        Fixture f = createFixture();
        String suf = UUID.randomUUID().toString().substring(0, 5).toUpperCase();

        ChartOfAccount salExp = new ChartOfAccount();
        salExp.setOrganizationId(f.orgId());
        salExp.setAccountCode("5100-" + suf);
        salExp.setAccountName("Salaries Expense");
        salExp.setAccountType(AccountType.EXPENSE);
        salExp.setNormalBalance(NormalBalance.DEBIT);
        salExp.setActive(true);
        salExp = coaRepository.save(salExp);

        ChartOfAccount netPayAcct = new ChartOfAccount();
        netPayAcct.setOrganizationId(f.orgId());
        netPayAcct.setAccountCode("2100-" + suf);
        netPayAcct.setAccountName("Net Salary Payable");
        netPayAcct.setAccountType(AccountType.LIABILITY);
        netPayAcct.setNormalBalance(NormalBalance.CREDIT);
        netPayAcct.setActive(true);
        netPayAcct = coaRepository.save(netPayAcct);

        SalaryComponentRequest compReq = new SalaryComponentRequest();
        compReq.setCode("BASIC");
        compReq.setName("Basic Salary");
        compReq.setCategory(SalaryComponentCategory.EARNING);
        compReq.setCalculationMethod(SalaryCalculationMethod.FIXED);
        compReq.setTaxable(true);
        compReq.setGlAccountId(salExp.getId());
        compReq.setActive(true);
        SalaryComponentResponse comp = componentService.createComponent(f.orgId(), compReq, f.ownerId(), f.ownerEmail());

        SalaryStructureLineRequest line = new SalaryStructureLineRequest();
        line.setSalaryComponentId(comp.getId());
        line.setCalculationMethod(SalaryCalculationMethod.FIXED);
        line.setAmount(new BigDecimal("30000.00"));
        line.setDisplayOrder(1);

        SalaryStructureRequest stReq = new SalaryStructureRequest();
        stReq.setCode("LOP-" + suf);
        stReq.setName("LOP Structure");
        stReq.setActive(true);
        stReq.setLines(List.of(line));
        SalaryStructureResponse struct = structureService.createStructure(f.orgId(), stReq, f.ownerId(), f.ownerEmail());

        EmployeeSalaryAssignmentRequest aReq = new EmployeeSalaryAssignmentRequest();
        aReq.setSalaryStructureId(struct.getId());
        aReq.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        assignmentService.createAssignment(f.orgId(), f.empId(), aReq, f.ownerId(), f.ownerEmail());

        // 2 full-day ABSENT records in 30-day April 2026 -> Rs. 2,000.00 LOP
        for (int day : List.of(10, 11)) {
            AttendanceRecordRequest ar = new AttendanceRecordRequest();
            ar.setEmployeeId(f.empId());
            ar.setAttendanceDate(LocalDate.of(2026, 4, day));
            ar.setStatus(AttendanceStatus.ABSENT);
            attendanceService.create(f.orgId(), ar, f.ownerId(), f.ownerEmail());
        }

        lopService.savePolicy(f.orgId(), Map.of("enabled", true, "deductAbsent", true, "missingAttendanceTreatment", "IGNORE"),
                f.ownerId(), f.ownerEmail());

        PayrollPeriodRequest pReq = new PayrollPeriodRequest();
        pReq.setPeriodName("Apr LOP " + suf);
        pReq.setPayrollYear(2026);
        pReq.setPayrollMonth(4);
        pReq.setPeriodStart(LocalDate.of(2026, 4, 1));
        pReq.setPeriodEnd(LocalDate.of(2026, 4, 30));
        PayrollPeriodResponse period = periodService.createPeriod(f.orgId(), pReq, f.ownerId(), f.ownerEmail());

        PayrollRunResponse run = runService.createRun(f.orgId(), period.getId(), f.ownerId(), f.ownerEmail());
        runService.calculateRun(f.orgId(), run.getId(), false, f.ownerId(), f.ownerEmail());
        // Recalculate to prove no double deduction
        PayrollRunResponse recalc = runService.calculateRun(f.orgId(), run.getId(), true, f.ownerId(), f.ownerEmail());
        assertEquals(0, new BigDecimal("30000.00").compareTo(recalc.getTotalEarnings()));
        assertEquals(0, new BigDecimal("28000.00").compareTo(recalc.getTotalNetPayable()));
        assertEquals(0, new BigDecimal("28000.00").compareTo(recalc.getTotalTaxableEarnings()));

        List<PayrollRunItemResponse> items = runService.getRunItems(f.orgId(), run.getId());
        assertEquals(1, items.size());
        assertEquals(0, new BigDecimal("30000.00").compareTo(items.get(0).getGrossBeforeLop()));
        assertEquals(0, new BigDecimal("2.00").compareTo(items.get(0).getLopDays()));
        assertEquals(0, new BigDecimal("2000.00").compareTo(items.get(0).getLopAmount()));
        assertEquals(0, new BigDecimal("28000.00").compareTo(items.get(0).getNetPayable()));

        runService.submitRun(f.orgId(), run.getId(), f.ownerId(), f.ownerEmail());
        runService.approveRun(f.orgId(), run.getId(), f.ownerId(), f.ownerEmail());
        runService.finalizeRun(f.orgId(), run.getId(), f.ownerId(), f.ownerEmail());

        PayrollAccrualPostRequest accrualReq = new PayrollAccrualPostRequest();
        accrualReq.setPostingDate(LocalDate.of(2026, 4, 30));
        accrualReq.setNetSalaryPayableAccountId(netPayAcct.getId());
        PayrollAccountingRecordResponse accrual = payrollAccountingService.postAccrual(
                f.orgId(), run.getId(), accrualReq, f.ownerId(), f.ownerEmail());

        List<JournalEntryLine> jeLines = journalEntryLineRepository.findByJournalEntryIdOrderByLineNumberAsc(accrual.getJournalEntryId());
        BigDecimal totalDr = jeLines.stream().map(JournalEntryLine::getDebitAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCr = jeLines.stream().map(JournalEntryLine::getCreditAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, new BigDecimal("28000.00").compareTo(totalDr));
        assertEquals(0, new BigDecimal("28000.00").compareTo(totalCr));
    }

    @Test
    void multiAccountLopWithPfDeductionBalancesAndExcessDeductionsFailExplicitly() {
        Fixture f = createFixture();
        String suf = UUID.randomUUID().toString().substring(0, 5).toUpperCase();

        ChartOfAccount basicExp = new ChartOfAccount();
        basicExp.setOrganizationId(f.orgId()); basicExp.setAccountCode("5101-" + suf);
        basicExp.setAccountName("Basic Salary Exp"); basicExp.setAccountType(AccountType.EXPENSE);
        basicExp.setNormalBalance(NormalBalance.DEBIT); basicExp.setActive(true);
        basicExp = coaRepository.save(basicExp);

        ChartOfAccount hraExp = new ChartOfAccount();
        hraExp.setOrganizationId(f.orgId()); hraExp.setAccountCode("5102-" + suf);
        hraExp.setAccountName("HRA Exp"); hraExp.setAccountType(AccountType.EXPENSE);
        hraExp.setNormalBalance(NormalBalance.DEBIT); hraExp.setActive(true);
        hraExp = coaRepository.save(hraExp);

        ChartOfAccount pfLiab = new ChartOfAccount();
        pfLiab.setOrganizationId(f.orgId()); pfLiab.setAccountCode("2101-" + suf);
        pfLiab.setAccountName("PF Payable"); pfLiab.setAccountType(AccountType.LIABILITY);
        pfLiab.setNormalBalance(NormalBalance.CREDIT); pfLiab.setActive(true);
        pfLiab = coaRepository.save(pfLiab);

        ChartOfAccount netPayAcct = new ChartOfAccount();
        netPayAcct.setOrganizationId(f.orgId()); netPayAcct.setAccountCode("2102-" + suf);
        netPayAcct.setAccountName("Net Salary Payable"); netPayAcct.setAccountType(AccountType.LIABILITY);
        netPayAcct.setNormalBalance(NormalBalance.CREDIT); netPayAcct.setActive(true);
        netPayAcct = coaRepository.save(netPayAcct);

        SalaryComponentRequest basicReq = new SalaryComponentRequest();
        basicReq.setCode("BASIC"); basicReq.setName("Basic"); basicReq.setCategory(SalaryComponentCategory.EARNING);
        basicReq.setCalculationMethod(SalaryCalculationMethod.FIXED); basicReq.setTaxable(true);
        basicReq.setGlAccountId(basicExp.getId()); basicReq.setActive(true);
        SalaryComponentResponse basicComp = componentService.createComponent(f.orgId(), basicReq, f.ownerId(), f.ownerEmail());

        SalaryComponentRequest hraReq = new SalaryComponentRequest();
        hraReq.setCode("HRA"); hraReq.setName("HRA"); hraReq.setCategory(SalaryComponentCategory.EARNING);
        hraReq.setCalculationMethod(SalaryCalculationMethod.FIXED); hraReq.setTaxable(true);
        hraReq.setGlAccountId(hraExp.getId()); hraReq.setActive(true);
        SalaryComponentResponse hraComp = componentService.createComponent(f.orgId(), hraReq, f.ownerId(), f.ownerEmail());

        SalaryComponentRequest pfReq = new SalaryComponentRequest();
        pfReq.setCode("PF"); pfReq.setName("Provident Fund"); pfReq.setCategory(SalaryComponentCategory.DEDUCTION);
        pfReq.setCalculationMethod(SalaryCalculationMethod.FIXED); pfReq.setTaxable(false);
        pfReq.setGlAccountId(pfLiab.getId()); pfReq.setActive(true);
        SalaryComponentResponse pfComp = componentService.createComponent(f.orgId(), pfReq, f.ownerId(), f.ownerEmail());

        SalaryStructureLineRequest l1 = new SalaryStructureLineRequest();
        l1.setSalaryComponentId(basicComp.getId()); l1.setCalculationMethod(SalaryCalculationMethod.FIXED);
        l1.setAmount(new BigDecimal("20000.00")); l1.setDisplayOrder(1);

        SalaryStructureLineRequest l2 = new SalaryStructureLineRequest();
        l2.setSalaryComponentId(hraComp.getId()); l2.setCalculationMethod(SalaryCalculationMethod.FIXED);
        l2.setAmount(new BigDecimal("10000.00")); l2.setDisplayOrder(2);

        SalaryStructureLineRequest l3 = new SalaryStructureLineRequest();
        l3.setSalaryComponentId(pfComp.getId()); l3.setCalculationMethod(SalaryCalculationMethod.FIXED);
        l3.setAmount(new BigDecimal("1800.00")); l3.setDisplayOrder(3);

        SalaryStructureRequest stReq = new SalaryStructureRequest();
        stReq.setCode("MULTI-" + suf); stReq.setName("Multi Acct Structure"); stReq.setActive(true);
        stReq.setLines(List.of(l1, l2, l3));
        SalaryStructureResponse struct = structureService.createStructure(f.orgId(), stReq, f.ownerId(), f.ownerEmail());

        EmployeeSalaryAssignmentRequest aReq = new EmployeeSalaryAssignmentRequest();
        aReq.setSalaryStructureId(struct.getId()); aReq.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        assignmentService.createAssignment(f.orgId(), f.empId(), aReq, f.ownerId(), f.ownerEmail());

        // 2 LOP days in 30-day April 2026 -> Rs 2,000.00 LOP; Gross 30,000 - PF 1,800 - LOP 2,000 = 26,200 Net
        for (int day : List.of(10, 11)) {
            AttendanceRecordRequest ar = new AttendanceRecordRequest();
            ar.setEmployeeId(f.empId()); ar.setAttendanceDate(LocalDate.of(2026, 4, day));
            ar.setStatus(AttendanceStatus.ABSENT);
            attendanceService.create(f.orgId(), ar, f.ownerId(), f.ownerEmail());
        }

        lopService.savePolicy(f.orgId(), Map.of("enabled", true, "deductAbsent", true, "missingAttendanceTreatment", "IGNORE"),
                f.ownerId(), f.ownerEmail());

        PayrollPeriodRequest pReq = new PayrollPeriodRequest();
        pReq.setPeriodName("Apr Multi " + suf); pReq.setPayrollYear(2026); pReq.setPayrollMonth(4);
        pReq.setPeriodStart(LocalDate.of(2026, 4, 1)); pReq.setPeriodEnd(LocalDate.of(2026, 4, 30));
        PayrollPeriodResponse period = periodService.createPeriod(f.orgId(), pReq, f.ownerId(), f.ownerEmail());

        PayrollRunResponse run = runService.createRun(f.orgId(), period.getId(), f.ownerId(), f.ownerEmail());
        PayrollRunResponse calc = runService.calculateRun(f.orgId(), run.getId(), false, f.ownerId(), f.ownerEmail());
        assertEquals(0, new BigDecimal("26200.00").compareTo(calc.getTotalNetPayable()));

        runService.submitRun(f.orgId(), run.getId(), f.ownerId(), f.ownerEmail());
        runService.approveRun(f.orgId(), run.getId(), f.ownerId(), f.ownerEmail());
        runService.finalizeRun(f.orgId(), run.getId(), f.ownerId(), f.ownerEmail());

        PayrollAccrualPostRequest accrualReq = new PayrollAccrualPostRequest();
        accrualReq.setPostingDate(LocalDate.of(2026, 4, 30));
        accrualReq.setNetSalaryPayableAccountId(netPayAcct.getId());
        PayrollAccountingRecordResponse accrual = payrollAccountingService.postAccrual(
                f.orgId(), run.getId(), accrualReq, f.ownerId(), f.ownerEmail());

        List<JournalEntryLine> jeLines = journalEntryLineRepository.findByJournalEntryIdOrderByLineNumberAsc(accrual.getJournalEntryId());
        BigDecimal totalDr = jeLines.stream().map(JournalEntryLine::getDebitAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCr = jeLines.stream().map(JournalEntryLine::getCreditAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        // Dr Basic 18,000 + Dr HRA 10,000 = 28,000; Cr PF 1,800 + Cr Net Payable 26,200 = 28,000
        assertEquals(0, new BigDecimal("28000.00").compareTo(totalDr));
        assertEquals(0, new BigDecimal("28000.00").compareTo(totalCr));

        // Verify excess deductions (PF 1,800 + 29 LOP days = 29,000 > 30,000) fail explicitly rather than clamping to 0
        PayrollPeriodRequest pReq2 = new PayrollPeriodRequest();
        pReq2.setPeriodName("May Excess " + suf); pReq2.setPayrollYear(2026); pReq2.setPayrollMonth(5);
        pReq2.setPeriodStart(LocalDate.of(2026, 5, 1)); pReq2.setPeriodEnd(LocalDate.of(2026, 5, 31));
        PayrollPeriodResponse period2 = periodService.createPeriod(f.orgId(), pReq2, f.ownerId(), f.ownerEmail());
        for (int day = 1; day <= 30; day++) {
            AttendanceRecordRequest ar = new AttendanceRecordRequest();
            ar.setEmployeeId(f.empId()); ar.setAttendanceDate(LocalDate.of(2026, 5, day));
            ar.setStatus(AttendanceStatus.ABSENT);
            attendanceService.create(f.orgId(), ar, f.ownerId(), f.ownerEmail());
        }
        PayrollRunResponse run2 = runService.createRun(f.orgId(), period2.getId(), f.ownerId(), f.ownerEmail());
        PayrollRunResponse calc2 = runService.calculateRun(f.orgId(), run2.getId(), false, f.ownerId(), f.ownerEmail());
        assertEquals(1, calc2.getFailedCount());
        assertThrows(IllegalStateException.class, () -> runService.submitRun(f.orgId(), run2.getId(), f.ownerId(), f.ownerEmail()));
    }

    @Test
    void securityFilterChainEnforcesAdminOnlyPolicyAndTenantIsolation() throws Exception {
        Fixture f = createFixture();
        mockMvc.perform(get("/api/hr/payroll/attendance/policy")
                        .param("organizationId", f.orgId().toString()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/hr/payroll/attendance/policy")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/payroll/attendance/policy")
                        .param("organizationId", f.otherOrgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/payroll/attendance/policy")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/payroll/attendance/policy")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isOk());
    }
}
