package com.virtualca.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.config.SecurityConfig;
import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.gst.GstItcAdjustmentRequest;
import com.virtualca.dto.gst.GstItcAdjustmentResponse;
import com.virtualca.dto.gst.GstItcRegisterResponse;
import com.virtualca.dto.gst.GstReturnPeriodResponse;
import com.virtualca.exception.GlobalExceptionHandler;
import com.virtualca.model.gst.*;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.security.OrganizationSecurityEvaluator;
import com.virtualca.service.gst.GstItcService;
import com.virtualca.service.gst.GstReturnPeriodService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({GstReturnController.class, GstItcController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class GstReturnAndItcControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @MockBean private GstReturnPeriodService periodService;
    @MockBean private GstItcService itcService;
    @MockBean private JwtTokenProvider jwtTokenProvider;
    @MockBean(name = "orgSecurity") private OrganizationSecurityEvaluator orgSecurity;

    private final UUID orgId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final String validToken = "valid.jwt.token";

    @BeforeEach
    void setUp() {
        when(jwtTokenProvider.validateToken(validToken)).thenReturn(true);
        when(jwtTokenProvider.getUserIdFromToken(validToken)).thenReturn(userId);
        when(jwtTokenProvider.getEmailFromToken(validToken)).thenReturn("owner@virtualca.com");
    }

    @Test
    void periodsAndItc_crossTenantDenied_returns403() throws Exception {
        when(orgSecurity.hasAccess(any(), eq(orgId), any())).thenReturn(false);

        mockMvc.perform(get("/api/gst/returns/periods")
                        .header("Authorization", "Bearer " + validToken)
                        .param("organizationId", orgId.toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/gst/itc/register")
                        .header("Authorization", "Bearer " + validToken)
                        .param("organizationId", orgId.toString())
                        .param("returnPeriodId", UUID.randomUUID().toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerCanGeneratePeriodsAndRecordItcAdjustment() throws Exception {
        UUID fyId = UUID.randomUUID();
        UUID periodId = UUID.randomUUID();
        when(orgSecurity.hasRole(any(), eq(orgId), eq(orgId), eq("OWNER"), eq("ADMIN"))).thenReturn(true);
        when(orgSecurity.hasAccess(any(), eq(orgId), eq(orgId))).thenReturn(true);

        GstReturnPeriodResponse pResp = new GstReturnPeriodResponse(
                periodId, orgId, fyId, "2026-04", GstFilingFrequency.MONTHLY,
                LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30), null,
                GstReturnPeriodStatus.OPEN, null, null, null);
        when(periodService.generatePeriodsForFinancialYear(eq(orgId), eq(fyId), eq(userId), any()))
                .thenReturn(List.of(pResp));

        mockMvc.perform(post("/api/gst/returns/periods/generate")
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString())
                        .param("organizationId", orgId.toString())
                        .param("financialYearId", fyId.toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].periodCode").value("2026-04"));

        GstItcAdjustmentRequest adjReq = new GstItcAdjustmentRequest();
        adjReq.setReturnPeriodId(periodId);
        adjReq.setEntryType(GstItcEntryType.REVERSAL_RULE_37);
        adjReq.setCgstAmount(new BigDecimal("50.00"));
        adjReq.setReason("Rule 37 reversal");

        GstItcAdjustmentResponse adjResp = new GstItcAdjustmentResponse(
                UUID.randomUUID(), periodId, null, null, null, GstItcEntryType.REVERSAL_RULE_37,
                new BigDecimal("50.00"), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                null, "Rule 37 reversal", null, userId, OffsetDateTime.now());
        when(itcService.recordAdjustment(eq(orgId), any(GstItcAdjustmentRequest.class), eq(userId), any()))
                .thenReturn(adjResp);

        mockMvc.perform(post("/api/gst/itc/adjustments")
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString())
                        .param("organizationId", orgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adjReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.entryType").value("REVERSAL_RULE_37"));

        when(itcService.getItcRegister(orgId, periodId, 0, 25))
                .thenReturn(new GstItcRegisterResponse(
                        periodId, "2026-04",
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        new PaginatedResponse<>(List.of(), 0, 25, 0L, 0, true)));

        mockMvc.perform(get("/api/gst/itc/register")
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString())
                        .param("organizationId", orgId.toString())
                        .param("returnPeriodId", periodId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodCode").value("2026-04"));
    }
}
