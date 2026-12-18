package com.virtualca.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.hr.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.hr.LeaveBalanceRepository;
import com.virtualca.repository.hr.LeaveBalanceTransactionRepository;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.hr.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class V39LeaveApprovalsHolidaysPostgresIntegrationTest {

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
    @Autowired private LeaveTypeService leaveTypeService;
    @Autowired private LeaveBalanceService leaveBalanceService;
    @Autowired private LeaveApplicationService leaveApplicationService;
    @Autowired private HolidayCalendarService holidayCalendarService;
    @Autowired private LeaveBalanceRepository leaveBalanceRepository;
    @Autowired private LeaveBalanceTransactionRepository txRepository;

    @Test
    void approvalsHolidaysReportsExportsSecurityAndConcurrencyWorkOnPostgres17() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 8);
        User owner = userRepository.save(User.builder().email("lc-own-" + sfx + "@test.in").fullName("Owner").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User adminEmp = userRepository.save(User.builder().email("lc-adm-" + sfx + "@test.in").fullName("AdminEmp").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User member = userRepository.save(User.builder().email("lc-mem-" + sfx + "@test.in").fullName("Member").passwordHash(passwordEncoder.encode("Secret#1234")).build());

        Organization org = organizationRepository.save(Organization.builder().businessName("Leave15C Org " + sfx).businessCategory("Services").country("India").currency("INR").interfaceLanguage("en").isActive(true).build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(owner.getId()).role("OWNER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(adminEmp.getId()).role("ADMIN").build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(member.getId()).role("MEMBER").build());

        String ownerToken = tokenProvider.generateToken(owner.getId(), owner.getEmail());
        String adminEmpToken = tokenProvider.generateToken(adminEmp.getId(), adminEmp.getEmail());
        String memberToken = tokenProvider.generateToken(member.getId(), member.getEmail());

        EmployeeRequest eReq = new EmployeeRequest();
        eReq.setEmployeeCode("EMP-" + sfx); eReq.setFirstName("Ananya"); eReq.setLastName("Rao");
        eReq.setWorkEmail(adminEmp.getEmail()); eReq.setPhone("9876543210");
        eReq.setEmploymentStatus(EmploymentStatus.ACTIVE); eReq.setEmploymentType(EmploymentType.FULL_TIME);
        eReq.setUserId(adminEmp.getId()); eReq.setJoiningDate(LocalDate.of(2026, 1, 1));
        EmployeeResponse emp = employeeService.createEmployee(org.getId(), eReq, owner.getId(), owner.getEmail());

        // Holiday calendar: Oct 2, 2026 is PUBLIC holiday
        HolidayCalendarRequest calReq = new HolidayCalendarRequest();
        calReq.setCode("IN-" + sfx); calReq.setName("India 2026"); calReq.setEffectiveFrom(LocalDate.of(2026, 1, 1)); calReq.setActive(true);
        HolidayCalendarResponse cal = holidayCalendarService.createCalendar(org.getId(), calReq, owner.getId(), owner.getEmail());
        HolidayCalendarEntryRequest entryReq = new HolidayCalendarEntryRequest();
        entryReq.setHolidayDate(LocalDate.of(2026, 10, 2)); entryReq.setHolidayName("Gandhi Jayanti"); entryReq.setHolidayType(HolidayType.PUBLIC);
        holidayCalendarService.addEntry(org.getId(), cal.getId(), entryReq, owner.getId(), owner.getEmail());

        LeaveTypeRequest ltReq = new LeaveTypeRequest();
        ltReq.setCode("EL-" + sfx); ltReq.setName("Earned Leave"); ltReq.setPaid(true);
        ltReq.setAllowHalfDay(true); ltReq.setAllowNegativeBalance(false); ltReq.setActive(true);
        LeaveTypeResponse lt = leaveTypeService.create(org.getId(), ltReq, owner.getId(), owner.getEmail());

        LeaveBalanceOpeningRequest openReq = new LeaveBalanceOpeningRequest();
        openReq.setEmployeeId(emp.getId()); openReq.setLeaveTypeId(lt.getId());
        openReq.setLeaveYear(2026); openReq.setDays(new BigDecimal("10.00"));
        leaveBalanceService.recordOpeningBalance(org.getId(), openReq, owner.getId(), owner.getEmail());

        // Future leave Oct 1..Oct 3 (Oct 2 is PUBLIC holiday -> 2.00 days!)
        LeaveApplicationRequest appReq = new LeaveApplicationRequest();
        appReq.setLeaveTypeId(lt.getId());
        appReq.setStartDate(LocalDate.of(2027, 10, 1));
        appReq.setEndDate(LocalDate.of(2027, 10, 3));
        appReq.setStartSession(LeaveSession.FULL);
        appReq.setEndSession(LeaveSession.FULL);
        // Add 2027-10-02 holiday to verify holiday exclusion in future year
        HolidayCalendarEntryRequest entry2027 = new HolidayCalendarEntryRequest();
        entry2027.setHolidayDate(LocalDate.of(2027, 10, 2)); entry2027.setHolidayName("Holiday 2027"); entry2027.setHolidayType(HolidayType.PUBLIC);
        holidayCalendarService.addEntry(org.getId(), cal.getId(), entry2027, owner.getId(), owner.getEmail());

        LeaveBalanceOpeningRequest open2027 = new LeaveBalanceOpeningRequest();
        open2027.setEmployeeId(emp.getId()); open2027.setLeaveTypeId(lt.getId());
        open2027.setLeaveYear(2027); open2027.setDays(new BigDecimal("5.00"));
        leaveBalanceService.recordOpeningBalance(org.getId(), open2027, owner.getId(), owner.getEmail());

        LeaveApplicationResponse draft = leaveApplicationService.createDraft(org.getId(), emp.getId(), appReq, adminEmp.getId(), adminEmp.getEmail());
        assertEquals(0, new BigDecimal("2.00").compareTo(draft.getTotalDays()));
        leaveApplicationService.submitApplication(org.getId(), draft.getId(), emp.getId(), adminEmp.getId(), adminEmp.getEmail());

        // Self-approval blocked even for ADMIN
        mockMvc.perform(post("/api/hr/leave/applications/" + draft.getId() + "/approve?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + adminEmpToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isBadRequest());

        // MEMBER cannot access org leave reports or exports
        mockMvc.perform(get("/api/hr/leave/reports/balances?leaveYear=2027&organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + memberToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/leave/reports/export/BALANCES?format=CSV&leaveYear=2027&organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + memberToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isForbidden());

        // Concurrent approval by 2 threads -> exactly 1 succeeds, 1 DEBIT ledger tx
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch latch = new CountDownLatch(1);
        Callable<Boolean> approveTask = () -> {
            latch.await();
            try {
                leaveApplicationService.approveApplication(org.getId(), draft.getId(), owner.getId(), owner.getEmail());
                return true;
            } catch (Exception ex) { return false; }
        };
        Future<Boolean> f1 = pool.submit(approveTask);
        Future<Boolean> f2 = pool.submit(approveTask);
        latch.countDown();
        assertEquals(1, (f1.get() ? 1 : 0) + (f2.get() ? 1 : 0));
        pool.shutdown();

        LeaveBalance balAfterApprove = leaveBalanceRepository
                .findByOrganizationIdAndEmployeeIdAndLeaveTypeIdAndLeaveYear(org.getId(), emp.getId(), lt.getId(), 2027)
                .orElseThrow();
        assertEquals(0, new BigDecimal("2.00").compareTo(balAfterApprove.getUsedDays()));
        assertEquals(0, BigDecimal.ZERO.compareTo(balAfterApprove.getPendingDays()));
        assertEquals(0, new BigDecimal("3.00").compareTo(balAfterApprove.getClosingBalance()));

        // Reports & Exports (CSV/XLSX/PDF)
        mockMvc.perform(get("/api/hr/leave/reports/balances?leaveYear=2027&organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].usedDays").value(2.0));

        for (String type : List.of("BALANCES", "DEPARTMENTS", "EMPLOYEES")) {
            for (String fmt : List.of("CSV", "XLSX", "PDF")) {
                MvcResult res = mockMvc.perform(get("/api/hr/leave/reports/export/" + type + "?format=" + fmt + "&leaveYear=2027&organizationId=" + org.getId())
                                .header("Authorization", "Bearer " + ownerToken)
                                .header("X-Org-Id", org.getId().toString()))
                        .andExpect(status().isOk())
                        .andReturn();
                assertTrue(res.getResponse().getContentAsByteArray().length > 0);
            }
        }

        // Cancel future APPROVED leave -> creates REVERSAL tx and restores closing balance to 5.00
        mockMvc.perform(post("/api/hr/leave/applications/" + draft.getId() + "/cancel?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Plans changed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        LeaveBalance balAfterCancel = leaveBalanceRepository
                .findByOrganizationIdAndEmployeeIdAndLeaveTypeIdAndLeaveYear(org.getId(), emp.getId(), lt.getId(), 2027)
                .orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(balAfterCancel.getUsedDays()));
        assertEquals(0, new BigDecimal("5.00").compareTo(balAfterCancel.getClosingBalance()));
        assertTrue(txRepository.existsByOrganizationIdAndLeaveBalanceIdAndTransactionTypeAndReferenceId(
                org.getId(), balAfterCancel.getId(), LeaveTransactionType.REVERSAL, draft.getId().toString()));
    }
}
