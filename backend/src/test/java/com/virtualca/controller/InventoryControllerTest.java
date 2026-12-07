package com.virtualca.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.config.SecurityConfig;
import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.inventory.*;
import com.virtualca.exception.GlobalExceptionHandler;
import com.virtualca.model.inventory.InventoryCostingMethod;
import com.virtualca.model.inventory.InventoryItemType;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.security.OrganizationSecurityEvaluator;
import com.virtualca.service.inventory.InventoryCategoryService;
import com.virtualca.service.inventory.InventoryItemService;
import com.virtualca.service.inventory.InventorySettingsService;
import com.virtualca.service.inventory.InventoryUnitService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(InventoryController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class InventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private InventorySettingsService settingsService;

    @MockBean
    private InventoryCategoryService categoryService;

    @MockBean
    private InventoryUnitService unitService;

    @MockBean
    private InventoryItemService itemService;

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
    void settings_enforcesTenantAndRolePermissions() throws Exception {
        InventorySettingsResponse res = new InventorySettingsResponse();
        res.setOrganizationId(orgId);
        res.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
        res.setAllowNegativeStock(false);

        when(orgSecurity.hasAccess(any(), eq(orgId), eq(orgId))).thenReturn(true);
        when(settingsService.getSettings(orgId)).thenReturn(res);

        mockMvc.perform(get("/api/inventory/settings")
                        .param("organizationId", orgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.costingMethod").value("WEIGHTED_AVERAGE"))
                .andExpect(jsonPath("$.allowNegativeStock").value(false));

        when(orgSecurity.hasRole(any(), eq(orgId), eq(orgId), eq("OWNER"), eq("ADMIN"))).thenReturn(false);
        InventorySettingsRequest req = new InventorySettingsRequest();
        req.setCostingMethod(InventoryCostingMethod.FIFO);

        mockMvc.perform(put("/api/inventory/settings")
                        .param("organizationId", orgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    void items_supportsCreateAndSearch() throws Exception {
        UUID unitId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();

        InventoryItemResponse itemRes = new InventoryItemResponse();
        itemRes.setId(itemId);
        itemRes.setOrganizationId(orgId);
        itemRes.setSku("SKU-100");
        itemRes.setName("Steel Rod");
        itemRes.setItemType(InventoryItemType.STOCK);
        itemRes.setBaseUnitId(unitId);
        itemRes.setBaseUnitCode("KG");
        itemRes.setPurchasePrice(new BigDecimal("50.0000"));
        itemRes.setSellingPrice(new BigDecimal("75.0000"));
        itemRes.setActive(true);

        when(orgSecurity.hasRole(any(), eq(orgId), eq(orgId), eq("OWNER"), eq("ADMIN"))).thenReturn(true);
        when(orgSecurity.hasAccess(any(), eq(orgId), eq(orgId))).thenReturn(true);
        when(itemService.createItem(eq(orgId), any(), any(), any())).thenReturn(itemRes);
        when(itemService.searchItems(eq(orgId), any(), any(), any(), any(), eq(0), eq(20)))
                .thenReturn(new PaginatedResponse<>(List.of(itemRes), 0, 20, 1, 1, true));

        InventoryItemRequest req = new InventoryItemRequest();
        req.setSku("SKU-100");
        req.setName("Steel Rod");
        req.setItemType(InventoryItemType.STOCK);
        req.setBaseUnitId(unitId);
        req.setPurchasePrice(new BigDecimal("50"));
        req.setSellingPrice(new BigDecimal("75"));
        req.setReorderLevel(new BigDecimal("10"));

        mockMvc.perform(post("/api/inventory/items")
                        .param("organizationId", orgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("SKU-100"))
                .andExpect(jsonPath("$.itemType").value("STOCK"));

        mockMvc.perform(get("/api/inventory/items")
                        .param("organizationId", orgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", orgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Steel Rod"));
    }
}
