package com.virtualca.service.gst;

import com.virtualca.dto.gst.GstReturnPeriodResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.FinancialYear;
import com.virtualca.model.gst.*;
import com.virtualca.repository.accounting.FinancialYearRepository;
import com.virtualca.repository.gst.GstReturnPeriodRepository;
import com.virtualca.repository.gst.GstReturnSubmissionRepository;
import com.virtualca.repository.gst.GstSettingsRepository;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GstReturnPeriodServiceTest {

    @Mock private GstReturnPeriodRepository periodRepository;
    @Mock private GstReturnSubmissionRepository submissionRepository;
    @Mock private GstSettingsRepository settingsRepository;
    @Mock private FinancialYearRepository financialYearRepository;
    @Mock private AuditLogService auditLogService;

    private GstReturnPeriodService service;
    private UUID orgId;
    private UUID userId;
    private UUID fyId;
    private FinancialYear fy;
    private GstSettings settings;

    @BeforeEach
    void setUp() {
        service = new GstReturnPeriodService(
                periodRepository, submissionRepository, settingsRepository, financialYearRepository, auditLogService);
        orgId = UUID.randomUUID();
        userId = UUID.randomUUID();
        fyId = UUID.randomUUID();

        fy = FinancialYear.builder()
                .id(fyId)
                .organizationId(orgId)
                .name("FY 2026-27")
                .startDate(LocalDate.of(2026, 4, 1))
                .endDate(LocalDate.of(2027, 3, 31))
                .build();

        settings = new GstSettings();
        settings.setOrganizationId(orgId);
        settings.setFilingFrequency(GstFilingFrequency.MONTHLY);
    }

    @Test
    void generateMonthlyPeriods_respectsIndianFyAndPreventsDuplicates() {
        when(financialYearRepository.findById(fyId)).thenReturn(Optional.of(fy));
        when(settingsRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));

        List<GstReturnPeriod> store = new ArrayList<>();
        when(periodRepository.existsByOrganizationIdAndPeriodCode(eq(orgId), any())).thenAnswer(inv -> {
            String code = inv.getArgument(1);
            return store.stream().anyMatch(p -> p.getPeriodCode().equals(code));
        });
        when(periodRepository.save(any(GstReturnPeriod.class))).thenAnswer(inv -> {
            GstReturnPeriod p = inv.getArgument(0);
            if (p.getId() == null) p.setId(UUID.randomUUID());
            store.add(p);
            return p;
        });
        when(periodRepository.findByOrganizationIdOrderByStartDateDesc(orgId)).thenAnswer(inv -> store);

        List<GstReturnPeriodResponse> firstRun = service.generatePeriodsForFinancialYear(orgId, fyId, userId, "owner@virtualca.com");
        assertEquals(12, firstRun.size());
        assertEquals("2026-04", firstRun.get(0).periodCode());
        assertEquals(LocalDate.of(2026, 4, 1), firstRun.get(0).startDate());
        assertEquals(LocalDate.of(2026, 4, 30), firstRun.get(0).endDate());
        assertEquals("2027-03", firstRun.get(11).periodCode());

        // Second call skips all 12 existing periods
        List<GstReturnPeriodResponse> secondRun = service.generatePeriodsForFinancialYear(orgId, fyId, userId, "owner@virtualca.com");
        assertEquals(12, secondRun.size());
        verify(periodRepository, times(12)).save(any());
    }

    @Test
    void generateQuarterlyPeriods_createsFourQrmpQuarters() {
        settings.setFilingFrequency(GstFilingFrequency.QUARTERLY);
        when(financialYearRepository.findById(fyId)).thenReturn(Optional.of(fy));
        when(settingsRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));

        List<GstReturnPeriod> store = new ArrayList<>();
        when(periodRepository.existsByOrganizationIdAndPeriodCode(eq(orgId), any())).thenReturn(false);
        when(periodRepository.save(any(GstReturnPeriod.class))).thenAnswer(inv -> {
            GstReturnPeriod p = inv.getArgument(0);
            p.setId(UUID.randomUUID());
            store.add(p);
            return p;
        });
        when(periodRepository.findByOrganizationIdOrderByStartDateDesc(orgId)).thenReturn(store);

        List<GstReturnPeriodResponse> quarters = service.generatePeriodsForFinancialYear(orgId, fyId, userId, "owner@virtualca.com");
        assertEquals(4, quarters.size());
        assertEquals("2026-Q1", quarters.get(0).periodCode());
        assertEquals(LocalDate.of(2026, 4, 1), quarters.get(0).startDate());
        assertEquals(LocalDate.of(2026, 6, 30), quarters.get(0).endDate());
        assertEquals("2026-Q4", quarters.get(3).periodCode());
        assertEquals(LocalDate.of(2027, 1, 1), quarters.get(3).startDate());
        assertEquals(LocalDate.of(2027, 3, 31), quarters.get(3).endDate());
    }

    @Test
    void crossOrganizationAndFinalizedPeriodProtection_enforced() {
        UUID otherOrg = UUID.randomUUID();
        when(financialYearRepository.findById(fyId)).thenReturn(Optional.of(fy));
        assertThrows(ResourceNotFoundException.class,
                () -> service.generatePeriodsForFinancialYear(otherOrg, fyId, userId, "owner@virtualca.com"));

        UUID periodId = UUID.randomUUID();
        GstReturnPeriod period = new GstReturnPeriod();
        period.setId(periodId);
        period.setOrganizationId(orgId);
        period.setPeriodCode("2026-04");
        period.setFilingFrequency(GstFilingFrequency.MONTHLY);
        period.setStartDate(LocalDate.of(2026, 4, 1));
        period.setEndDate(LocalDate.of(2026, 4, 30));
        period.setStatus(GstReturnPeriodStatus.OPEN);

        // Independent GSTR-1 FINALIZED while GSTR-3B is DRAFT
        GstReturnSubmission gstr1Sub = new GstReturnSubmission();
        gstr1Sub.setStatus(GstReturnSubmissionStatus.FINALIZED);
        GstReturnSubmission gstr3bSub = new GstReturnSubmission();
        gstr3bSub.setStatus(GstReturnSubmissionStatus.DRAFT);

        when(periodRepository.findByIdAndOrganizationId(periodId, orgId)).thenReturn(Optional.of(period));
        when(submissionRepository.findTopByOrganizationIdAndReturnPeriodIdAndReturnTypeOrderByRevisionNumberDesc(
                orgId, periodId, GstReturnType.GSTR1)).thenReturn(Optional.of(gstr1Sub));
        when(submissionRepository.findTopByOrganizationIdAndReturnPeriodIdAndReturnTypeOrderByRevisionNumberDesc(
                orgId, periodId, GstReturnType.GSTR3B)).thenReturn(Optional.of(gstr3bSub));

        GstReturnPeriodResponse resp = service.getPeriodById(orgId, periodId);
        assertEquals(GstReturnSubmissionStatus.FINALIZED, resp.gstr1Status());
        assertEquals(GstReturnSubmissionStatus.DRAFT, resp.gstr3bStatus());

        when(periodRepository.findByOrganizationIdAndDateWithin(orgId, LocalDate.of(2026, 4, 15)))
                .thenReturn(List.of(period));
        when(submissionRepository.existsByOrganizationIdAndReturnPeriodIdAndStatusIn(eq(orgId), eq(periodId), any()))
                .thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> service.validatePeriodOpenForPosting(orgId, LocalDate.of(2026, 4, 15)));
    }
}
