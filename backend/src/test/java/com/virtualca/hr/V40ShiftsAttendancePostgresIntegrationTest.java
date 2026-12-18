package com.virtualca.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.hr.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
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
import java.time.*;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class V40ShiftsAttendancePostgresIntegrationTest {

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
    @Autowired private WorkShiftService workShiftService;
    @Autowired private EmployeeShiftAssignmentService shiftAssignmentService;
    @Autowired private AttendanceService attendanceService;
    @Autowired private LeaveTypeService leaveTypeService;
    @Autowired private LeaveBalanceService leaveBalanceService;
    @Autowired private LeaveApplicationService leaveApplicationService;
    @Autowired private HolidayCalendarService holidayCalendarService;

    private record Fixture(UUID orgId, UUID otherOrgId, UUID ownerId, String ownerEmail,
                           UUID memberId, String memberEmail, UUID empId, UUID shiftId,
                           String ownerToken, String memberToken) {}

    private Fixture createFixture() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User owner = new User();
        owner.setEmail("att-owner-" + s + "@example.com");
        owner.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        owner.setFullName("Att Owner");
        owner = userRepository.save(owner);

        User member = new User();
        member.setEmail("att-member-" + s + "@example.com");
        member.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        member.setFullName("Att Member");
        member = userRepository.save(member);

        Organization org = organizationRepository.save(Organization.builder()
                .businessName("Att Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder()
                .businessName("Other Att Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

        OrganizationMember om = new OrganizationMember();
        om.setOrganizationId(org.getId()); om.setUserId(owner.getId()); om.setRole("OWNER");
        memberRepository.save(om);

        OrganizationMember mm = new OrganizationMember();
        mm.setOrganizationId(org.getId()); mm.setUserId(member.getId()); mm.setRole("MEMBER");
        memberRepository.save(mm);

        EmployeeRequest er = new EmployeeRequest();
        er.setEmployeeCode("EMP-" + s);
        er.setFirstName("Riya");
        er.setLastName("Patel");
        er.setWorkEmail(member.getEmail());
        er.setPhone("9876543210");
        er.setUserId(member.getId());
        er.setJoiningDate(LocalDate.of(2026, 1, 1));
        er.setEmploymentStatus(EmploymentStatus.ACTIVE);
        er.setEmploymentType(EmploymentType.FULL_TIME);
        EmployeeResponse emp = employeeService.createEmployee(org.getId(), er, owner.getId(), owner.getEmail());

        WorkShiftRequest sr = new WorkShiftRequest();
        sr.setCode("GEN-" + s);
        sr.setName("General Shift");
        sr.setStartTime(LocalTime.of(9, 30));
        sr.setEndTime(LocalTime.of(18, 30));
        sr.setOvernight(false);
        sr.setTimezone("Asia/Kolkata");
        sr.setGracePeriodMinutes(10);
        sr.setEarlyDepartureThresholdMinutes(10);
        sr.setFullDayMinMinutes(480);
        sr.setHalfDayMinMinutes(240);
        sr.setWeeklyOffDays(List.of(DayOfWeek.SUNDAY));
        sr.setActive(true);
        WorkShiftResponse shift = workShiftService.create(org.getId(), sr, owner.getId(), owner.getEmail());

        return new Fixture(
                org.getId(), otherOrg.getId(), owner.getId(), owner.getEmail(),
                member.getId(), member.getEmail(), emp.getId(), shift.getId(),
                tokenProvider.generateToken(owner.getId(), owner.getEmail()),
                tokenProvider.generateToken(member.getId(), member.getEmail())
        );
    }

    @Test
    void concurrentShiftAssignmentsAllowExactlyOneOverlappingActive() throws Exception {
        Fixture f = createFixture();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> task = () -> {
                EmployeeShiftAssignmentRequest req = new EmployeeShiftAssignmentRequest();
                req.setEmployeeId(f.empId());
                req.setShiftId(f.shiftId());
                req.setEffectiveFrom(LocalDate.of(2026, 7, 1));
                ready.countDown();
                start.await();
                try {
                    shiftAssignmentService.assign(f.orgId(), req, f.ownerId(), f.ownerEmail());
                    return true;
                } catch (RuntimeException ex) {
                    return false;
                }
            };
            Future<Boolean> f1 = pool.submit(task);
            Future<Boolean> f2 = pool.submit(task);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            int successes = (f1.get(15, TimeUnit.SECONDS) ? 1 : 0) + (f2.get(15, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, successes, "Exactly one concurrent overlapping shift assignment must succeed");
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void concurrentDuplicateDailyAttendanceAllowsExactlyOne() throws Exception {
        Fixture f = createFixture();
        LocalDate date = LocalDate.of(2026, 7, 6);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> task = () -> {
                AttendanceRecordRequest req = new AttendanceRecordRequest();
                req.setEmployeeId(f.empId());
                req.setAttendanceDate(date);
                req.setShiftId(f.shiftId());
                req.setStatus(AttendanceStatus.PRESENT);
                req.setCheckInAt(OffsetDateTime.of(2026, 7, 6, 9, 30, 0, 0, ZoneOffset.of("+05:30")));
                req.setCheckOutAt(OffsetDateTime.of(2026, 7, 6, 18, 30, 0, 0, ZoneOffset.of("+05:30")));
                ready.countDown();
                start.await();
                try {
                    attendanceService.create(f.orgId(), req, f.ownerId(), f.ownerEmail());
                    return true;
                } catch (RuntimeException ex) {
                    return false;
                }
            };
            Future<Boolean> f1 = pool.submit(task);
            Future<Boolean> f2 = pool.submit(task);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            int successes = (f1.get(15, TimeUnit.SECONDS) ? 1 : 0) + (f2.get(15, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, successes, "Exactly one concurrent daily attendance record must succeed");
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void leaveHolidaySyncIdempotentRespectsConflictsOptionalHolidayAndStaleRemoval() {
        Fixture f = createFixture();
        EmployeeShiftAssignmentRequest assignReq = new EmployeeShiftAssignmentRequest();
        assignReq.setEmployeeId(f.empId());
        assignReq.setShiftId(f.shiftId());
        assignReq.setEffectiveFrom(LocalDate.of(2026, 8, 1));
        shiftAssignmentService.assign(f.orgId(), assignReq, f.ownerId(), f.ownerEmail());

        // Holiday calendar: 1 PUBLIC holiday, 1 OPTIONAL holiday
        HolidayCalendarRequest calReq = new HolidayCalendarRequest();
        calReq.setCode("HC-" + UUID.randomUUID().toString().substring(0, 6));
        calReq.setName("Main Calendar");
        calReq.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        HolidayCalendarResponse cal = holidayCalendarService.createCalendar(f.orgId(), calReq, f.ownerId(), f.ownerEmail());

        HolidayCalendarEntryRequest pubHol = new HolidayCalendarEntryRequest();
        pubHol.setHolidayDate(LocalDate.of(2026, 8, 15));
        pubHol.setHolidayName("Independence Day");
        pubHol.setHolidayType(HolidayType.PUBLIC);
        holidayCalendarService.addEntry(f.orgId(), cal.getId(), pubHol, f.ownerId(), f.ownerEmail());

        HolidayCalendarEntryRequest optHol = new HolidayCalendarEntryRequest();
        optHol.setHolidayDate(LocalDate.of(2026, 8, 14));
        optHol.setHolidayName("Optional Holiday");
        optHol.setHolidayType(HolidayType.OPTIONAL);
        holidayCalendarService.addEntry(f.orgId(), cal.getId(), optHol, f.ownerId(), f.ownerEmail());

        // Paid leave approved on Aug 17-18 (future relative to leave cancel test using 2027)
        LeaveTypeRequest ltReq = new LeaveTypeRequest();
        ltReq.setCode("PL-" + UUID.randomUUID().toString().substring(0, 5));
        ltReq.setName("Paid Leave");
        ltReq.setPaid(true);
        ltReq.setAllowHalfDay(true);
        ltReq.setActive(true);
        LeaveTypeResponse lt = leaveTypeService.create(f.orgId(), ltReq, f.ownerId(), f.ownerEmail());

        LeaveBalanceOpeningRequest ob = new LeaveBalanceOpeningRequest();
        ob.setEmployeeId(f.empId()); ob.setLeaveTypeId(lt.getId()); ob.setLeaveYear(2027); ob.setDays(new BigDecimal("10.00"));
        leaveBalanceService.recordOpeningBalance(f.orgId(), ob, f.ownerId(), f.ownerEmail());

        LeaveApplicationRequest lar = new LeaveApplicationRequest();
        lar.setEmployeeId(f.empId()); lar.setLeaveTypeId(lt.getId());
        lar.setStartDate(LocalDate.of(2027, 1, 11)); lar.setEndDate(LocalDate.of(2027, 1, 12));
        LeaveApplicationResponse draft = leaveApplicationService.createDraft(f.orgId(), f.empId(), lar, f.ownerId(), f.ownerEmail());
        leaveApplicationService.submitApplication(f.orgId(), draft.getId(), null, f.ownerId(), f.ownerEmail());
        leaveApplicationService.approveApplication(f.orgId(), draft.getId(), f.ownerId(), f.ownerEmail());

        // Manual attendance conflict on Aug 15 should NOT be overwritten
        AttendanceRecordRequest man = new AttendanceRecordRequest();
        man.setEmployeeId(f.empId()); man.setAttendanceDate(LocalDate.of(2026, 8, 15));
        man.setStatus(AttendanceStatus.PRESENT);
        man.setCheckInAt(OffsetDateTime.of(2026, 8, 15, 9, 30, 0, 0, ZoneOffset.of("+05:30")));
        man.setCheckOutAt(OffsetDateTime.of(2026, 8, 15, 18, 30, 0, 0, ZoneOffset.of("+05:30")));
        attendanceService.create(f.orgId(), man, f.ownerId(), f.ownerEmail());

        AttendanceSyncResultResponse res1 = attendanceService.syncLeaveAndHolidays(
                f.orgId(), LocalDate.of(2026, 8, 14), LocalDate.of(2026, 8, 16), f.empId(), f.ownerId(), f.ownerEmail());
        // Aug 14 is OPTIONAL -> skipped; Aug 15 is MANUAL conflict -> skipped; Aug 16 is SUNDAY -> WEEKLY_OFF created
        assertEquals(1, res1.getCreatedCount());
        assertEquals(1, res1.getSkippedManualConflictCount());

        // Re-running sync is idempotent
        AttendanceSyncResultResponse res2 = attendanceService.syncLeaveAndHolidays(
                f.orgId(), LocalDate.of(2026, 8, 14), LocalDate.of(2026, 8, 16), f.empId(), f.ownerId(), f.ownerEmail());
        assertEquals(0, res2.getCreatedCount());
        assertEquals(0, res2.getUpdatedCount());

        // Sync approved leave in Jan 2027, then cancel leave and verify stale LEAVE_SYNC removed
        AttendanceSyncResultResponse leaveSync1 = attendanceService.syncLeaveAndHolidays(
                f.orgId(), LocalDate.of(2027, 1, 11), LocalDate.of(2027, 1, 12), f.empId(), f.ownerId(), f.ownerEmail());
        assertEquals(2, leaveSync1.getCreatedCount());

        leaveApplicationService.cancelApplication(f.orgId(), draft.getId(), "Plans changed", null, f.ownerId(), f.ownerEmail());
        AttendanceSyncResultResponse leaveSync2 = attendanceService.syncLeaveAndHolidays(
                f.orgId(), LocalDate.of(2027, 1, 11), LocalDate.of(2027, 1, 12), f.empId(), f.ownerId(), f.ownerEmail());
        assertEquals(2, leaveSync2.getRemovedStaleCount());
    }

    @Test
    void securityFilterChainEnforcesRolesAndSelfServiceIsolation() throws Exception {
        Fixture f = createFixture();
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/hr/shifts")
                        .param("organizationId", f.orgId().toString()))
                .andExpect(status().isUnauthorized());

        // MEMBER cannot access admin shifts or org-wide daily attendance -> 403
        mockMvc.perform(get("/api/hr/shifts")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/attendance/daily")
                        .param("organizationId", f.orgId().toString())
                        .param("date", "2026-07-06")
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isForbidden());

        // Cross-org access rejected -> 403
        mockMvc.perform(get("/api/hr/shifts")
                        .param("organizationId", f.otherOrgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());

        // Mismatched X-Org-Id rejected -> 403
        mockMvc.perform(get("/api/hr/shifts")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());

        // MEMBER can access own attendance self-service summary -> 200
        mockMvc.perform(get("/api/hr/self-service/attendance/summary")
                        .param("organizationId", f.orgId().toString())
                        .param("year", "2026")
                        .param("month", "7")
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isOk());
    }
}
