package com.virtualca.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.config.SecurityConfig;
import com.virtualca.dto.gst.GstSettingsRequest;
import com.virtualca.dto.gst.GstSettingsResponse;
import com.virtualca.dto.gst.GstinValidationResponse;
import com.virtualca.exception.GlobalExceptionHandler;
import com.virtualca.model.gst.GstRegistrationType;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.security.OrganizationSecurityEvaluator;
import com.virtualca.service.gst.GstFoundationService;
import com.virtualca.service.gst.GstinValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(GstController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class GstControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private GstFoundationService gstFoundationService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean(name = "orgSecurity")
    private OrganizationSecurityEvaluator orgSecurity;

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
    void validateGstin_authenticated_returnsValidationResult() throws Exception {
        String gstin = "27AAACP1234A1Z" + GstinValidator.computeCheckDigit("27AAACP1234A1Z");
        when(gstFoundationService.validateGstin(gstin))
                .thenReturn(new GstinValidationResponse(true, gstin, "27", "AAACP1234A", "Valid Indian GSTIN"));

        mockMvc.perform(post("/api/gst/validate-gstin")
                        .header("Authorization", "Bearer " + validToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("gstin", gstin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.stateCode").value("27"));
    }

    @Test
    void getSettings_crossTenantDenied_returns403() throws Exception {
        when(orgSecurity.hasAccess(any(), eq(orgId), any())).thenReturn(false);

        mockMvc.perform(get("/api/gst/settings")
                        .header("Authorization", "Bearer " + validToken)
                        .param("organizationId", orgId.toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void upsertSettings_ownerAllowed_returns200() throws Exception {
        String gstin = "27AAACP1234A1Z" + GstinValidator.computeCheckDigit("27AAACP1234A1Z");
        when(orgSecurity.hasRole(any(), eq(orgId), eq(orgId), eq("OWNER"), eq("ADMIN"))).thenReturn(true);

        GstSettingsResponse resp = new GstSettingsResponse();
        resp.setOrganizationId(orgId);
        resp.setGstin(gstin);
        resp.setStateCode("27");
        when(gstFoundationService.upsertSettings(eq(orgId), any(GstSettingsRequest.class), eq(userId))).thenReturn(resp);

        GstSettingsRequest req = new GstSettingsRequest();
        req.setGstin(gstin);
        req.setLegalName("Virtual CA Retail Pvt Ltd");
        req.setRegistrationType(GstRegistrationType.REGULAR);
        req.setEffectiveFrom(LocalDate.of(2026, 4, 1));

        mockMvc.perform(put("/api/gst/settings")
                        .header("Authorization", "Bearer " + validToken)
                        .param("organizationId", orgId.toString())
                        .header("X-Org-Id", orgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gstin").value(gstin))
                .andExpect(jsonPath("$.stateCode").value("27"));
    }
}
