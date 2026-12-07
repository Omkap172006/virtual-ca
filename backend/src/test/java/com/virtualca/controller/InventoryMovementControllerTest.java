package com.virtualca.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.config.SecurityConfig;
import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.inventory.*;
import com.virtualca.exception.GlobalExceptionHandler;
import com.virtualca.model.inventory.InventoryMovementStatus;
import com.virtualca.model.inventory.InventoryMovementType;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.security.OrganizationSecurityEvaluator;
import com.virtualca.service.inventory.InventoryMovementService;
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

@WebMvcTest(InventoryMovementController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class InventoryMovementControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private InventoryMovementService movementService;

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
        when(jwtTokenProvider.getEmailFromToken(validToken)).thenReturn("owner@test.com");
    }

    @Test
    void balancesAndMovements_enforceRolePermissions() throws Exception {
        StockBalanceResponse bal = new StockBalanceResponse();
        bal.setId(UUID.randomUUID());
        bal.setOrganizationId(orgId);
        bal.setItemName("Steel Bolt");
        bal.setQuantityOnHand(new BigDecimal("10.0000"));

        when(orgSecurity.hasAccess(any(), eq(orgId), eq(orgId))).thenReturn(true);
        when(movementService.getBalances(eq(orgId), any(), any(), eq(0), eq(20)))
                .thenReturn(new PaginatedResponse<>(List.of(bal), 0, 20, 1, 1, true));

        mockMvc.perform(get("/api/inventory/balances")
                        .param("organizationId", orgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].itemName").value("Steel Bolt"));

        // MEMBER forbidden from creating receipt
        when(orgSecurity.hasRole(any(), eq(orgId), eq(orgId), eq("OWNER"), eq("ADMIN"))).thenReturn(false);
        StockReceiptRequest req = new StockReceiptRequest();
        req.setMovementDate(LocalDate.of(2026, 4, 10));
        StockReceiptRequest.Line line = new StockReceiptRequest.Line();
        line.setItemId(UUID.randomUUID());
        line.setWarehouseId(UUID.randomUUID());
        line.setUnitId(UUID.randomUUID());
        line.setQuantity(BigDecimal.TEN);
        line.setUnitCost(BigDecimal.ONE);
        req.setLines(List.of(line));

        mockMvc.perform(post("/api/inventory/movements/receipt")
                        .param("organizationId", orgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        // OWNER allowed
        when(orgSecurity.hasRole(any(), eq(orgId), eq(orgId), eq("OWNER"), eq("ADMIN"))).thenReturn(true);
        StockMovementResponse created = new StockMovementResponse();
        created.setId(UUID.randomUUID());
        created.setMovementNumber("MOV-2026-00001");
        created.setMovementType(InventoryMovementType.PURCHASE_RECEIPT);
        created.setStatus(InventoryMovementStatus.DRAFT);
        when(movementService.createReceipt(eq(orgId), any(), any(), any())).thenReturn(created);

        mockMvc.perform(post("/api/inventory/movements/receipt")
                        .param("organizationId", orgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.movementNumber").value("MOV-2026-00001"));
    }
}
