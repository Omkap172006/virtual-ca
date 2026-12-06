package com.virtualca.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.config.SecurityConfig;
import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.gst.GstDocumentLineRequest;
import com.virtualca.dto.gst.GstDocumentRequest;
import com.virtualca.dto.gst.GstDocumentResponse;
import com.virtualca.dto.gst.GstOriginalDocumentOption;
import com.virtualca.exception.GlobalExceptionHandler;
import com.virtualca.model.gst.GstDocumentStatus;
import com.virtualca.model.gst.GstDocumentType;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.security.OrganizationSecurityEvaluator;
import com.virtualca.service.gst.GstDocumentService;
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
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(GstDocumentController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class GstDocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private GstDocumentService documentService;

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
    void getDocuments_crossTenantDenied_returns403() throws Exception {
        when(orgSecurity.hasAccess(any(), eq(orgId), any())).thenReturn(false);

        mockMvc.perform(get("/api/gst/documents")
                        .header("Authorization", "Bearer " + validToken)
                        .param("organizationId", orgId.toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void createDocument_ownerAllowed_returns201() throws Exception {
        when(orgSecurity.hasRole(any(), eq(orgId), eq(orgId), eq("OWNER"), eq("ADMIN"))).thenReturn(true);

        GstDocumentResponse resp = new GstDocumentResponse();
        resp.setId(UUID.randomUUID());
        resp.setOrganizationId(orgId);
        resp.setDocumentNumber("INV-2026-0001");
        resp.setStatus(GstDocumentStatus.DRAFT);
        when(documentService.createDocument(eq(orgId), any(GstDocumentRequest.class), eq(userId), any())).thenReturn(resp);

        GstDocumentLineRequest line = new GstDocumentLineRequest();
        line.setDescription("Item");
        line.setQuantity(BigDecimal.ONE);
        line.setUnitPrice(new BigDecimal("100.00"));
        line.setAccountId(UUID.randomUUID());

        GstDocumentRequest req = new GstDocumentRequest();
        req.setDocumentType(GstDocumentType.SALES_INVOICE);
        req.setDocumentDate(LocalDate.of(2026, 4, 1));
        req.setPartyId(UUID.randomUUID());
        req.setLines(List.of(line));

        mockMvc.perform(post("/api/gst/documents")
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString())
                        .param("organizationId", orgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentNumber").value("INV-2026-0001"));
    }

    @Test
    void getDocuments_withSearchAndFilters_forwardsSearchParam() throws Exception {
        when(orgSecurity.hasAccess(any(), eq(orgId), eq(orgId))).thenReturn(true);
        GstDocumentResponse item = new GstDocumentResponse();
        item.setId(UUID.randomUUID());
        item.setDocumentNumber("INV-2026-0042");
        item.setPartyName("Sahyadri Traders");

        when(documentService.getDocuments(
                eq(orgId), eq(GstDocumentType.SALES_INVOICE), eq(GstDocumentStatus.POSTED),
                eq(null), eq(null), eq(null), eq("Sahyadri"), eq(1), eq(20)))
                .thenReturn(new PaginatedResponse<>(List.of(item), 1, 20, 25L, 2, true));

        mockMvc.perform(get("/api/gst/documents")
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString())
                        .param("organizationId", orgId.toString())
                        .param("type", "SALES_INVOICE")
                        .param("status", "POSTED")
                        .param("search", "Sahyadri")
                        .param("page", "1")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.content[0].documentNumber").value("INV-2026-0042"));
    }

    @Test
    void getEligibleOriginalDocuments_enforcesTenantAccessAndReturnsOptions() throws Exception {
        when(orgSecurity.hasAccess(any(), eq(orgId), any())).thenReturn(false);
        mockMvc.perform(get("/api/gst/documents/eligible-originals")
                        .header("Authorization", "Bearer " + validToken)
                        .param("organizationId", orgId.toString())
                        .param("documentType", "SALES_CREDIT_NOTE"))
                .andExpect(status().isForbidden());

        when(orgSecurity.hasAccess(any(), eq(orgId), eq(orgId))).thenReturn(true);
        GstOriginalDocumentOption opt = new GstOriginalDocumentOption(
                UUID.randomUUID(), "INV-2026-0010", GstDocumentType.SALES_INVOICE,
                UUID.randomUUID(), "Acme Corp", LocalDate.of(2026, 4, 5), new BigDecimal("1180.00"));
        when(documentService.getEligibleOriginalDocuments(eq(orgId), eq(GstDocumentType.SALES_CREDIT_NOTE), eq(null), eq("INV"), eq(0), eq(20)))
                .thenReturn(new PaginatedResponse<>(List.of(opt), 0, 20, 1L, 1, true));

        mockMvc.perform(get("/api/gst/documents/eligible-originals")
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString())
                        .param("organizationId", orgId.toString())
                        .param("documentType", "SALES_CREDIT_NOTE")
                        .param("search", "INV"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].documentNumber").value("INV-2026-0010"))
                .andExpect(jsonPath("$.content[0].partyName").value("Acme Corp"));
    }
}
