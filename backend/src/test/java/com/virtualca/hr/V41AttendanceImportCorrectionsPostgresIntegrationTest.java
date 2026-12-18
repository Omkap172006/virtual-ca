package com.virtualca.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.hr.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.hr.AttendanceCorrectionHistoryRepository;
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

import java.time.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class V41AttendanceImportCorrectionsPostgresIntegrationTest {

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
    @Autowired private HolidayCalendarService holidayCalendarService;
    @Autowired private OptionalHolidayService optionalHolidayService;
    @Autowired private AttendanceService attendanceService;
    @Autowired private AttendanceImportService importService;
    @Autowired private AttendanceCorrectionService correctionService;
    @Autowired private AttendanceReportService reportService;
    @Autowired private AttendanceRecordRepository attendanceRepository;
    @Autowired private AttendanceCorrectionHistoryRepository historyRepository;

    private record Fixture(UUID orgId, UUID otherOrgId, UUID ownerId, String ownerEmail,
                           UUID memberId, UUID unlinkedMemberId, UUID empId, String empCode,
                           UUID shiftId, String ownerToken, String memberToken, String unlinkedToken) {}

    private Fixture createFixture() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User owner = new User();
        owner.setEmail("s15e-owner-" + s + "@example.com");
        owner.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        owner.setFullName("S15E Owner");
        owner = userRepository.save(owner);

        User member = new User();
        member.setEmail("s15e-mem-" + s + "@example.com");
        member.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        member.setFullName("S15E Member");
        member = userRepository.save(member);

        User unlinked = new User();
        unlinked.setEmail("s15e-unl-" + s + "@example.com");
        unlinked.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        unlinked.setFullName("S15E Unlinked");
        unlinked = userRepository.save(unlinked);

        Organization org = organizationRepository.save(Organization.builder()
                .businessName("S15E Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder()
                .businessName("S15E Other " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

        OrganizationMember om = new OrganizationMember();
        om.setOrganizationId(org.getId()); om.setUserId(owner.getId()); om.setRole("OWNER");
        memberRepository.save(om);

        OrganizationMember mm = new OrganizationMember();
        mm.setOrganizationId(org.getId()); mm.setUserId(member.getId()); mm.setRole("MEMBER");
        memberRepository.save(mm);

        OrganizationMember um = new OrganizationMember();
        um.setOrganizationId(org.getId()); um.setUserId(unlinked.getId()); um.setRole("MEMBER");
        memberRepository.save(um);

        String empCode = "E15E-" + s;
        EmployeeRequest er = new EmployeeRequest();
        er.setEmployeeCode(empCode);
        er.setFirstName("Aarav");
        er.setLastName("Mehta");
        er.setWorkEmail(member.getEmail());
        er.setPhone("9876543210");
        er.setUserId(member.getId());
        er.setJoiningDate(LocalDate.of(2026, 1, 1));
        er.setEmploymentStatus(EmploymentStatus.ACTIVE);
        er.setEmploymentType(EmploymentType.FULL_TIME);
        EmployeeResponse emp = employeeService.createEmployee(org.getId(), er, owner.getId(), owner.getEmail());

        WorkShiftRequest sr = new WorkShiftRequest();
        sr.setCode("SHIFT-" + s);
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

        EmployeeShiftAssignmentRequest ar = new EmployeeShiftAssignmentRequest();
        ar.setEmployeeId(emp.getId());
        ar.setShiftId(shift.getId());
        ar.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        shiftAssignmentService.assign(org.getId(), ar, owner.getId(), owner.getEmail());

        return new Fixture(
                org.getId(), otherOrg.getId(), owner.getId(), owner.getEmail(),
                member.getId(), unlinked.getId(), emp.getId(), empCode, shift.getId(),
                tokenProvider.generateToken(owner.getId(), owner.getEmail()),
                tokenProvider.generateToken(member.getId(), member.getEmail()),
                tokenProvider.generateToken(unlinked.getId(), unlinked.getEmail())
        );
    }

    @Test
    void optionalHolidaySelectionApprovalSyncAndCancellation() {
        Fixture f = createFixture();
        HolidayCalendarRequest calReq = new HolidayCalendarRequest();
        calReq.setCode("OPT-" + UUID.randomUUID().toString().substring(0, 5));
        calReq.setName("Optional Calendar");
        calReq.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        HolidayCalendarResponse cal = holidayCalendarService.createCalendar(f.orgId(), calReq, f.ownerId(), f.ownerEmail());

        HolidayCalendarEntryRequest entryReq = new HolidayCalendarEntryRequest();
        entryReq.setHolidayDate(LocalDate.of(2026, 11, 9));
        entryReq.setHolidayName("Restricted Festival");
        entryReq.setHolidayType(HolidayType.OPTIONAL);
        HolidayCalendarResponse.EntryDto entry = holidayCalendarService.addEntry(f.orgId(), cal.getId(), entryReq, f.ownerId(), f.ownerEmail());

        // 1. Unselected optional holiday creates NO record
        AttendanceSyncResultResponse s0 = attendanceService.syncLeaveAndHolidays(
                f.orgId(), LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 9), f.empId(), f.ownerId(), f.ownerEmail());
        assertEquals(0, s0.getCreatedCount());

        // 2. Employee requests and OWNER approves -> sync creates HOLIDAY
        Map<String, Object> sel = optionalHolidayService.requestSelection(f.orgId(), f.empId(), entry.getId(), "Festival", f.memberId(), "mem@example.com");
        UUID selId = (UUID) sel.get("id");
        optionalHolidayService.decideSelection(f.orgId(), selId, true, null, f.ownerId(), f.ownerEmail());

        AttendanceSyncResultResponse s1 = attendanceService.syncLeaveAndHolidays(
                f.orgId(), LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 9), f.empId(), f.ownerId(), f.ownerEmail());
        assertEquals(1, s1.getCreatedCount());

        // 3. Repeated sync is idempotent
        AttendanceSyncResultResponse s2 = attendanceService.syncLeaveAndHolidays(
                f.orgId(), LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 9), f.empId(), f.ownerId(), f.ownerEmail());
        assertEquals(0, s2.getCreatedCount());
        assertEquals(0, s2.getUpdatedCount());

        // 4. Cancel selection -> sync removes stale LEAVE_SYNC record
        optionalHolidayService.cancelSelection(f.orgId(), selId, f.empId(), "Changed plans", f.memberId(), "mem@example.com");
        AttendanceSyncResultResponse s3 = attendanceService.syncLeaveAndHolidays(
                f.orgId(), LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 9), f.empId(), f.ownerId(), f.ownerEmail());
        assertEquals(1, s3.getRemovedStaleCount());
    }

    @Test
    void csvImportValidatesRejectsInvalidSkipsManualAndDetectsDuplicates() {
        Fixture f = createFixture();
        // Existing MANUAL record on 2026-09-01 must NOT be overwritten
        AttendanceRecordRequest man = new AttendanceRecordRequest();
        man.setEmployeeId(f.empId()); man.setAttendanceDate(LocalDate.of(2026, 9, 1));
        man.setStatus(AttendanceStatus.PRESENT);
        man.setCheckInAt(OffsetDateTime.of(2026, 9, 1, 9, 30, 0, 0, ZoneOffset.of("+05:30")));
        man.setCheckOutAt(OffsetDateTime.of(2026, 9, 1, 18, 30, 0, 0, ZoneOffset.of("+05:30")));
        attendanceService.create(f.orgId(), man, f.ownerId(), f.ownerEmail());

        String csv = "employee_code,attendance_date,status,shift_code,check_in_at,check_out_at,remarks\n"
                + f.empCode() + ",2026-09-01,ABSENT,,,,Should skip manual\n"
                + f.empCode() + ",2026-09-02,PRESENT,,2026-09-02T09:30:00+05:30,2026-09-02T18:30:00+05:30,Valid row\n"
                + f.empCode() + ",2026-09-02,PRESENT,,, ,Dup in file\n"
                + "UNKNOWN,2026-09-03,PRESENT,,,,Bad employee\n";

        Map<String, Object> preview = importService.previewCsv(f.orgId(), "sep.csv", csv);
        assertEquals(4, preview.get("totalRows"));
        assertEquals(1, preview.get("acceptedRows"));
        assertEquals(1, preview.get("skippedRows"));
        assertEquals(1, preview.get("duplicateRows"));
        assertEquals(1, preview.get("rejectedRows"));

        Map<String, Object> committed = importService.importCsv(f.orgId(), "sep.csv", csv, f.ownerId(), f.ownerEmail());
        assertEquals(1, committed.get("acceptedRows"));
        assertEquals(Boolean.FALSE, committed.get("duplicateFileDetected"));

        // Re-submitting identical CSV flags duplicate file and adds 0 new records
        Map<String, Object> repeat = importService.importCsv(f.orgId(), "sep.csv", csv, f.ownerId(), f.ownerEmail());
        assertEquals(Boolean.TRUE, repeat.get("duplicateFileDetected"));
        assertEquals(0, repeat.get("acceptedRows"));

        // Verify CSV export formula sanitization
        String exported = new String(reportService.exportCsv(List.of(Map.of("note", "=SUM(A1:A2)"))));
        assertTrue(exported.contains("'=SUM(A1:A2)"));
    }

    @Test
    void concurrentCorrectionsPreserveImmutableHistoryAndRespectPayrollLock() throws Exception {
        Fixture f = createFixture();
        AttendanceRecordRequest req = new AttendanceRecordRequest();
        req.setEmployeeId(f.empId());
        req.setAttendanceDate(LocalDate.of(2026, 9, 10));
        req.setStatus(AttendanceStatus.ABSENT);
        AttendanceRecordResponse created = attendanceService.create(f.orgId(), req, f.ownerId(), f.ownerEmail());

        // Mandatory reason check
        assertThrows(IllegalArgumentException.class, () ->
                correctionService.correctAttendance(f.orgId(), created.getId(), AttendanceStatus.PRESENT, null,
                        null, null, null, null, "no", false, f.ownerId(), f.ownerEmail()));

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> task1 = () -> {
                ready.countDown(); start.await();
                correctionService.correctAttendance(f.orgId(), created.getId(), AttendanceStatus.HALF_DAY, null,
                        OffsetDateTime.of(2026, 9, 10, 9, 30, 0, 0, ZoneOffset.of("+05:30")),
                        OffsetDateTime.of(2026, 9, 10, 14, 0, 0, 0, ZoneOffset.of("+05:30")),
                        null, "Half day fix", "Biometric sync delay", false, f.ownerId(), f.ownerEmail());
                return true;
            };
            Callable<Boolean> task2 = () -> {
                ready.countDown(); start.await();
                correctionService.correctAttendance(f.orgId(), created.getId(), AttendanceStatus.PRESENT, null,
                        OffsetDateTime.of(2026, 9, 10, 9, 30, 0, 0, ZoneOffset.of("+05:30")),
                        OffsetDateTime.of(2026, 9, 10, 18, 30, 0, 0, ZoneOffset.of("+05:30")),
                        null, "Full day fix", "Manager approved regularization", false, f.ownerId(), f.ownerEmail());
                return true;
            };
            Future<Boolean> r1 = pool.submit(task1);
            Future<Boolean> r2 = pool.submit(task2);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            assertTrue(r1.get(15, TimeUnit.SECONDS));
            assertTrue(r2.get(15, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }

        // Both append-only history rows must be preserved
        assertEquals(2, historyRepository.findByOrganizationIdAndAttendanceRecordIdOrderByCorrectedAtDesc(
                f.orgId(), created.getId()).size());

        // Payroll-locked attendance cannot be corrected
        AttendanceRecord rec = attendanceRepository.findByIdAndOrganizationId(created.getId(), f.orgId()).orElseThrow();
        rec.setPayrollRunId(UUID.randomUUID());
        attendanceRepository.save(rec);
        assertThrows(IllegalStateException.class, () ->
                correctionService.correctAttendance(f.orgId(), created.getId(), AttendanceStatus.ABSENT, null,
                        null, null, null, null, "Attempt on locked row", false, f.ownerId(), f.ownerEmail()));
    }

    @Test
    void securityFilterChainAndSelfServiceEmployeeResolutionEnforced() throws Exception {
        Fixture f = createFixture();
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/hr/attendance/import/batches")
                        .param("organizationId", f.orgId().toString()))
                .andExpect(status().isUnauthorized());

        // MEMBER forbidden on admin import/corrections/reports -> 403
        mockMvc.perform(get("/api/hr/attendance/import/batches")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/attendance/corrections")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isForbidden());

        // Cross-org rejected -> 403
        mockMvc.perform(get("/api/hr/attendance/reports/departments")
                        .param("organizationId", f.otherOrgId().toString())
                        .param("startDate", "2026-09-01").param("endDate", "2026-09-30")
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());

        // Mismatched X-Org-Id -> 403
        mockMvc.perform(get("/api/hr/self-service/attendance/summary")
                        .param("organizationId", f.orgId().toString())
                        .param("year", "2026").param("month", "9")
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());

        // Unlinked MEMBER on self-service -> 404 (no employee profile linked)
        mockMvc.perform(get("/api/hr/self-service/attendance/summary")
                        .param("organizationId", f.orgId().toString())
                        .param("year", "2026").param("month", "9")
                        .header("Authorization", "Bearer " + f.unlinkedToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isNotFound());

        // Linked MEMBER on self-service -> 200
        mockMvc.perform(get("/api/hr/self-service/attendance/summary")
                        .param("organizationId", f.orgId().toString())
                        .param("year", "2026").param("month", "9")
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isOk());
    }
}
