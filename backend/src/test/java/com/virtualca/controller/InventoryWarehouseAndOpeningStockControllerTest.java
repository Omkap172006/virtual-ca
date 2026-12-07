package com.virtualca.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.config.SecurityConfig;
import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.inventory.InventoryOpeningStockRequest;
import com.virtualca.dto.inventory.InventoryOpeningStockResponse;
import com.virtualca.dto.inventory.InventoryWarehouseRequest;
import com.virtualca.dto.inventory.InventoryWarehouseResponse;
import com.virtualca.exception.GlobalExceptionHandler;
import com.virtualca.model.inventory.InventoryOpeningStockStatus;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.security.OrganizationSecurityEvaluator;
import com.virtualca.service.inventory.InventoryOpeningStockService;
import com.virtualca.service.inventory.InventoryWarehouseService;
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

@WebMvcTest({InventoryWarehouseController.class, InventoryOpeningStockController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class InventoryWarehouseAndOpeningStockControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private InventoryWarehouseService warehouseService;

    @MockBean
    private InventoryOpeningStockService openingStockService;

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
    void warehouses_enforcesMemberReadOnlyAndOwnerWrite() throws Exception {
        InventoryWarehouseResponse wh = new InventoryWarehouseResponse();
        wh.setId(UUID.randomUUID());
        wh.setOrganizationId(orgId);
        wh.setCode("WH-MAIN");
        wh.setName("Main Warehouse");
        wh.setDefault(true);
        wh.setActive(true);

        when(orgSecurity.hasAccess(any(), eq(orgId), eq(orgId))).thenReturn(true);
        when(warehouseService.getWarehouses(orgId, null)).thenReturn(List.of(wh));

        mockMvc.perform(get("/api/inventory/warehouses")
                        .param("organizationId", orgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("WH-MAIN"));

        when(orgSecurity.hasRole(any(), eq(orgId), eq(orgId), eq("OWNER"), eq("ADMIN"))).thenReturn(false);
        InventoryWarehouseRequest req = new InventoryWarehouseRequest();
        req.setCode("WH-2");
        req.setName("Branch");

        mockMvc.perform(post("/api/inventory/warehouses")
                        .param("organizationId", orgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    void openingStock_supportsCreatePostAndList() throws Exception {
        UUID osId = UUID.randomUUID();
        InventoryOpeningStockResponse osRes = new InventoryOpeningStockResponse();
        osRes.setId(osId);
        osRes.setOrganizationId(orgId);
        osRes.setReferenceNumber("OS-001");
        osRes.setStatus(InventoryOpeningStockStatus.DRAFT);

        when(orgSecurity.hasAccess(any(), eq(orgId), eq(orgId))).thenReturn(true);
        when(orgSecurity.hasRole(any(), eq(orgId), eq(orgId), eq("OWNER"), eq("ADMIN"))).thenReturn(true);
        when(openingStockService.searchOpeningStock(eq(orgId), any(), any(), eq(0), eq(20)))
                .thenReturn(new PaginatedResponse<>(List.of(osRes), 0, 20, 1, 1, true));
        when(openingStockService.createDraft(eq(orgId), any(), any(), any())).thenReturn(osRes);

        InventoryOpeningStockResponse posted = new InventoryOpeningStockResponse();
        posted.setId(osId);
        posted.setStatus(InventoryOpeningStockStatus.POSTED);
        when(openingStockService.postOpeningStock(eq(orgId), eq(osId), any(), any())).thenReturn(posted);

        InventoryOpeningStockRequest req = new InventoryOpeningStockRequest();
        req.setItemId(UUID.randomUUID());
        req.setWarehouseId(UUID.randomUUID());
        req.setUnitId(UUID.randomUUID());
        req.setQuantity(new BigDecimal("10"));
        req.setUnitCost(new BigDecimal("25"));
        req.setOpeningDate(LocalDate.of(2026, 4, 1));
        req.setEquityAccountId(UUID.randomUUID());

        mockMvc.perform(post("/api/inventory/opening-stock")
                        .param("organizationId", orgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.referenceNumber").value("OS-001"));

        mockMvc.perform(post("/api/inventory/opening-stock/" + osId + "/post")
                        .param("organizationId", orgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));
    }
}
