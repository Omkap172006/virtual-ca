package com.virtualca.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.config.SecurityConfig;
import com.virtualca.dto.AccountUpdateRequest;
import com.virtualca.dto.EmailChangeRequest;
import com.virtualca.dto.PasswordChangeRequest;
import com.virtualca.dto.UserResponse;
import com.virtualca.exception.GlobalExceptionHandler;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.security.OrganizationSecurityEvaluator;
import com.virtualca.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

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
    void getProfile_authenticated_returnsProfile() throws Exception {
        UserResponse user = UserResponse.builder().id(testUserId).fullName("Atharva").email("user@virtualca.com").active(true).build();
        when(userService.getUserProfile(testUserId)).thenReturn(user);

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + validToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Atharva"))
                .andExpect(jsonPath("$.email").value("user@virtualca.com"));
    }

    @Test
    void updateProfile_validRequest_returnsUpdatedProfile() throws Exception {
        AccountUpdateRequest req = new AccountUpdateRequest("Updated Name");
        UserResponse updated = UserResponse.builder().id(testUserId).fullName("Updated Name").email("user@virtualca.com").active(true).build();
        when(userService.updateProfile(eq(testUserId), any(AccountUpdateRequest.class))).thenReturn(updated);

        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", "Bearer " + validToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Updated Name"));
    }

    @Test
    void changePassword_validRequest_returnsNoContent() throws Exception {
        PasswordChangeRequest req = new PasswordChangeRequest("OldPass123!", "NewPass123!");
        doNothing().when(userService).changePassword(eq(testUserId), any(PasswordChangeRequest.class));

        mockMvc.perform(put("/api/users/me/password")
                        .header("Authorization", "Bearer " + validToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNoContent());
    }

    @Test
    void changeEmail_validRequest_returnsUpdatedProfile() throws Exception {
        EmailChangeRequest req = new EmailChangeRequest("newemail@virtualca.com", "CurrentPass123!");
        UserResponse updated = UserResponse.builder().id(testUserId).fullName("Atharva").email("newemail@virtualca.com").active(true).build();
        when(userService.changeEmail(eq(testUserId), any(EmailChangeRequest.class))).thenReturn(updated);

        mockMvc.perform(put("/api/users/me/email")
                        .header("Authorization", "Bearer " + validToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("newemail@virtualca.com"));
    }
}

