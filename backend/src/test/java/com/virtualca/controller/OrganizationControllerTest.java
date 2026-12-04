package com.virtualca.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.config.SecurityConfig;
import com.virtualca.dto.*;
import com.virtualca.exception.GlobalExceptionHandler;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.security.OrganizationSecurityEvaluator;
import com.virtualca.service.OrganizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrganizationController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class OrganizationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private OrganizationService organizationService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean(name = "orgSecurity")
    private OrganizationSecurityEvaluator orgSecurity;

    private final UUID testUserId = UUID.randomUUID();
    private final String validToken = "valid.jwt.token";

    @BeforeEach
    void setUp() {
        when(jwtTokenProvider.validateToken(validToken)).thenReturn(true);
        when(jwtTokenProvider.getUserIdFromToken(validToken)).thenReturn(testUserId);
        when(jwtTokenProvider.getEmailFromToken(validToken)).thenReturn("user@virtualca.com");
    }

    @Test
    void options_preflightRequest_handledSuccessfullyWithCorsHeaders() throws Exception {
        mockMvc.perform(options("/api/organizations")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type,x-org-id"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void getOrganization_withoutAuth_returnsUnauthorizedWithStructuredError() throws Exception {
        UUID orgId = UUID.randomUUID();
        mockMvc.perform(get("/api/organizations/" + orgId)
                        .header("X-Org-Id", orgId.toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Full authentication is required to access this resource"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void getOrganization_withMismatchingOrgId_returnsForbiddenForIsolation() throws Exception {
        UUID targetOrgId = UUID.randomUUID();
        UUID otherOrgId = UUID.randomUUID();

        when(orgSecurity.hasAccess(any(), eq(targetOrgId), eq(otherOrgId))).thenReturn(false);

        mockMvc.perform(get("/api/organizations/" + targetOrgId)
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", otherOrgId.toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("Access denied: insufficient permissions or organization mismatch"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void getOrganization_withMatchingOrgIdAndAuthorizedMembership_returnsOk() throws Exception {
        UUID orgId = UUID.randomUUID();
        OrganizationResponse response = OrganizationResponse.builder()
                .id(orgId)
                .businessName("My Retail Shop")
                .businessCategory("Retail & E-commerce")
                .country("India")
                .interfaceLanguage("mr")
                .currency("INR")
                .build();

        when(orgSecurity.hasAccess(any(), eq(orgId), eq(orgId))).thenReturn(true);
        when(organizationService.getOrganization(eq(orgId), any())).thenReturn(response);

        mockMvc.perform(get("/api/organizations/" + orgId)
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orgId.toString()))
                .andExpect(jsonPath("$.businessName").value("My Retail Shop"));
    }

    @Test
    void getOrganization_notFound_returns404WithStructuredError() throws Exception {
        UUID orgId = UUID.randomUUID();
        when(orgSecurity.hasAccess(any(), eq(orgId), eq(orgId))).thenReturn(true);
        when(organizationService.getOrganization(eq(orgId), any()))
                .thenThrow(new ResourceNotFoundException("Organization not found with id: " + orgId));

        mockMvc.perform(get("/api/organizations/" + orgId)
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Organization not found with id: " + orgId))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void createOrganization_withAuth_returnsOk() throws Exception {
        OrganizationCreateRequest request = new OrganizationCreateRequest(
                "My Retail Shop", "Retail & E-commerce", "India", "mr", "INR"
        );
        UUID createdId = UUID.randomUUID();
        OrganizationResponse response = OrganizationResponse.builder()
                .id(createdId)
                .businessName(request.getBusinessName())
                .businessCategory(request.getBusinessCategory())
                .country(request.getCountry())
                .interfaceLanguage(request.getInterfaceLanguage())
                .currency(request.getCurrency())
                .build();

        when(organizationService.createOrganization(any(OrganizationCreateRequest.class), any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/organizations")
                        .header("Authorization", "Bearer " + validToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(createdId.toString()))
                .andExpect(jsonPath("$.businessName").value("My Retail Shop"));
    }

    @Test
    void getUserOrganizations_returnsList() throws Exception {
        OrganizationResponse response = OrganizationResponse.builder()
                .id(UUID.randomUUID())
                .businessName("My Retail Shop")
                .currentRole("OWNER")
                .build();

        when(organizationService.getUserOrganizations(testUserId)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/organizations")
                        .header("Authorization", "Bearer " + validToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].businessName").value("My Retail Shop"))
                .andExpect(jsonPath("$[0].currentRole").value("OWNER"));
    }

    @Test
    void softDeleteOrganization_authorizedOwner_returnsNoContent() throws Exception {
        UUID orgId = UUID.randomUUID();
        when(orgSecurity.hasRole(any(), eq(orgId), eq(orgId), eq("OWNER"))).thenReturn(true);
        doNothing().when(organizationService).softDeleteOrganization(eq(orgId), any(), any());

        mockMvc.perform(delete("/api/organizations/" + orgId)
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString()))
                .andExpect(status().isNoContent());
    }

    @Test
    void restoreOrganization_authorizedOwner_returnsOk() throws Exception {
        UUID orgId = UUID.randomUUID();
        OrganizationResponse response = OrganizationResponse.builder().id(orgId).businessName("Restored").isActive(true).build();
        when(orgSecurity.hasRoleForRestore(any(), eq(orgId), eq(orgId), eq("OWNER"))).thenReturn(true);
        when(organizationService.restoreOrganization(eq(orgId), any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/organizations/" + orgId + "/restore")
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isActive").value(true));
    }

    @Test
    void getMembers_authorized_returnsList() throws Exception {
        UUID orgId = UUID.randomUUID();
        MemberResponse member = new MemberResponse(UUID.randomUUID(), testUserId, "Atharva", "atharva@test.com", "OWNER", null);
        when(orgSecurity.hasAccess(any(), eq(orgId), eq(orgId))).thenReturn(true);
        when(organizationService.getMembers(orgId)).thenReturn(List.of(member));

        mockMvc.perform(get("/api/organizations/" + orgId + "/members")
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("atharva@test.com"));
    }

    @Test
    void updateOrganization_withMatchingOrgIdAndAuthorizedMembership_returnsOk() throws Exception {
        UUID orgId = UUID.randomUUID();
        OrganizationUpdateRequest request = new OrganizationUpdateRequest(
                "Updated Shop", "Retail & E-commerce", "India", "mr", "INR"
        );
        OrganizationResponse response = OrganizationResponse.builder()
                .id(orgId)
                .businessName("Updated Shop")
                .businessCategory("Retail & E-commerce")
                .country("India")
                .interfaceLanguage("mr")
                .currency("INR")
                .build();

        when(orgSecurity.hasRole(any(), eq(orgId), eq(orgId), eq("OWNER"), eq("ADMIN"))).thenReturn(true);
        when(organizationService.updateOrganization(eq(orgId), any(OrganizationUpdateRequest.class), any(), any())).thenReturn(response);

        mockMvc.perform(put("/api/organizations/" + orgId)
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orgId.toString()))
                .andExpect(jsonPath("$.businessName").value("Updated Shop"));
    }

    @Test
    void unexpectedError_returns500WithoutLeakingInternalDetails() throws Exception {
        UUID orgId = UUID.randomUUID();
        when(orgSecurity.hasAccess(any(), eq(orgId), eq(orgId))).thenReturn(true);
        when(organizationService.getOrganization(eq(orgId), any()))
                .thenThrow(new RuntimeException("SQL syntax error near /secret/db_password.txt on thread pool-1"));

        mockMvc.perform(get("/api/organizations/" + orgId)
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("Internal Server Error"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred. Please try again later."))
                .andExpect(content().string(not(containsString("db_password"))))
                .andExpect(content().string(not(containsString("secret"))));
    }
}
