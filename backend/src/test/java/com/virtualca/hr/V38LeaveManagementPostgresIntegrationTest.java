package com.virtualca.hr;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.dto.hr.*;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.hr.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.hr.LeaveBalanceRepository;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class V38LeaveManagementPostgresIntegrationTest {

    @DynamicPropertySource
    static void postgresProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("TEST_POSTGRES_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv("TEST_POSTGRES_PASSWORD"));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JwtTokenProvider tokenProvider;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private OrganizationMemberRepository memberRepository;
    @Autowired private EmployeeService employeeService;
    @Autowired private LeaveTypeService leaveTypeService;
    @Autowired private LeaveBalanceService leaveBalanceService;
    @Autowired private LeaveApplicationService leaveApplicationService;
    @Autowired private LeaveBalanceRepository leaveBalanceRepository;

    @Test
    void leaveFoundationSecurityOverlapAndConcurrencyWorkflowOnPostgres17() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 8);
        User owner = userRepository.save(User.builder().email("lv-own-" + sfx + "@test.in").fullName("Owner").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User empUserA = userRepository.save(User.builder().email("lv-empa-" + sfx + "@test.in").fullName("EmpA").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User empUserB = userRepository.save(User.builder().email("lv-empb-" + sfx + "@test.in").fullName("EmpB").passwordHash(passwordEncoder.encode("Secret#1234")).build());

        Organization org = organizationRepository.save(Organization.builder().businessName("Leave Org " + sfx).businessCategory("Services").country("India").currency("INR").interfaceLanguage("en").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder().businessName("Other Leave Org " + sfx).businessCategory("Services").country("India").currency("INR").interfaceLanguage("en").isActive(true).build());

        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(owner.getId()).role("OWNER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(empUserA.getId()).role("MEMBER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(empUserB.getId()).role("MEMBER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(otherOrg.getId()).userId(owner.getId()).role("OWNER").build());

        String ownerToken = tokenProvider.generateToken(owner.getId(), owner.getEmail());
        String empAToken = tokenProvider.generateToken(empUserA.getId(), empUserA.getEmail());
        String empBToken = tokenProvider.generateToken(empUserB.getId(), empUserB.getEmail());

        EmployeeRequest eReqA = new EmployeeRequest();
        eReqA.setEmployeeCode("LA-" + sfx); eReqA.setFirstName("Riya"); eReqA.setLastName("Patel");
        eReqA.setWorkEmail(empUserA.getEmail()); eReqA.setPhone("9876543210");
        eReqA.setEmploymentStatus(EmploymentStatus.ACTIVE); eReqA.setEmploymentType(EmploymentType.FULL_TIME);
        eReqA.setUserId(empUserA.getId()); eReqA.setJoiningDate(LocalDate.of(2026, 1, 1));
        EmployeeResponse empA = employeeService.createEmployee(org.getId(), eReqA, owner.getId(), owner.getEmail());

        EmployeeRequest eReqB = new EmployeeRequest();
        eReqB.setEmployeeCode("LB-" + sfx); eReqB.setFirstName("Kabir"); eReqB.setLastName("Shah");
        eReqB.setWorkEmail(empUserB.getEmail()); eReqB.setPhone("9876543211");
        eReqB.setEmploymentStatus(EmploymentStatus.ACTIVE); eReqB.setEmploymentType(EmploymentType.FULL_TIME);
        eReqB.setUserId(empUserB.getId()); eReqB.setJoiningDate(LocalDate.of(2026, 1, 1));
        EmployeeResponse empB = employeeService.createEmployee(org.getId(), eReqB, owner.getId(), owner.getEmail());

        LeaveTypeRequest ltReq = new LeaveTypeRequest();
        ltReq.setCode("CL-" + sfx); ltReq.setName("Casual Leave"); ltReq.setPaid(true);
        ltReq.setAllowHalfDay(true); ltReq.setAllowNegativeBalance(false); ltReq.setActive(true);
        LeaveTypeResponse lt = leaveTypeService.create(org.getId(), ltReq, owner.getId(), owner.getEmail());

        LeaveBalanceOpeningRequest openReq = new LeaveBalanceOpeningRequest();
        openReq.setEmployeeId(empA.getId()); openReq.setLeaveTypeId(lt.getId());
        openReq.setLeaveYear(2026); openReq.setDays(new BigDecimal("10.00"));
        leaveBalanceService.recordOpeningBalance(org.getId(), openReq, owner.getId(), owner.getEmail());

        // Real Spring Security filter chain checks
        mockMvc.perform(get("/api/hr/leave/types?organizationId=" + org.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/hr/leave/types?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + empAToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/leave/types?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", otherOrg.getId().toString()))
                .andExpect(status().isForbidden());

        // Self-service ignores spoofed employeeId and resolves empA from JWT principal
        LeaveApplicationRequest selfReq = new LeaveApplicationRequest();
        selfReq.setEmployeeId(empB.getId()); // spoof attempt
        selfReq.setLeaveTypeId(lt.getId());
        selfReq.setStartDate(LocalDate.of(2026, 6, 1));
        selfReq.setEndDate(LocalDate.of(2026, 6, 2));
        selfReq.setStartSession(LeaveSession.FULL);
        selfReq.setEndSession(LeaveSession.FULL);
        selfReq.setReason("Family event");

        String bodyJson = mockMvc.perform(post("/api/hr/self-service/leave/applications?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + empAToken)
                        .header("X-Org-Id", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(selfReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.employeeId").value(empA.getId().toString()))
                .andExpect(jsonPath("$.totalDays").value(2.0))
                .andReturn().getResponse().getContentAsString();

        LeaveApplicationResponse appA1 = objectMapper.readValue(bodyJson, LeaveApplicationResponse.class);

        // empB cannot view empA's leave application
        mockMvc.perform(get("/api/hr/self-service/leave/applications/" + appA1.getId() + "?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + empBToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isNotFound());

        // Concurrent overlapping submission test with CountDownLatch
        LeaveApplicationRequest overlapReq = new LeaveApplicationRequest();
        overlapReq.setLeaveTypeId(lt.getId());
        overlapReq.setStartDate(LocalDate.of(2026, 6, 2));
        overlapReq.setEndDate(LocalDate.of(2026, 6, 3));
        overlapReq.setStartSession(LeaveSession.FULL);
        overlapReq.setEndSession(LeaveSession.FULL);
        LeaveApplicationResponse appA2 = leaveApplicationService.createDraft(org.getId(), empA.getId(), overlapReq, empUserA.getId(), empUserA.getEmail());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch latch = new CountDownLatch(1);
        Callable<Boolean> submitTask1 = () -> {
            latch.await();
            try {
                leaveApplicationService.submitApplication(org.getId(), appA1.getId(), empA.getId(), empUserA.getId(), empUserA.getEmail());
                return true;
            } catch (Exception ex) { return false; }
        };
        Callable<Boolean> submitTask2 = () -> {
            latch.await();
            try {
                leaveApplicationService.submitApplication(org.getId(), appA2.getId(), empA.getId(), empUserA.getId(), empUserA.getEmail());
                return true;
            } catch (Exception ex) { return false; }
        };
        Future<Boolean> f1 = pool.submit(submitTask1);
        Future<Boolean> f2 = pool.submit(submitTask2);
        latch.countDown();
        assertEquals(1, (f1.get() ? 1 : 0) + (f2.get() ? 1 : 0));
        pool.shutdown();

        // Pending days reserved (2.00), used days remains 0.00
        LeaveBalance bal = leaveBalanceRepository
                .findByOrganizationIdAndEmployeeIdAndLeaveTypeIdAndLeaveYear(org.getId(), empA.getId(), lt.getId(), 2026)
                .orElseThrow();
        assertEquals(0, new BigDecimal("2.00").compareTo(bal.getPendingDays()));
        assertEquals(0, BigDecimal.ZERO.compareTo(bal.getUsedDays()));
    }
}
