package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.fixedassets.FixedAssetCategoryRequest;
import com.virtualca.dto.accounting.fixedassets.FixedAssetCategoryResponse;
import com.virtualca.dto.accounting.fixedassets.FixedAssetRequest;
import com.virtualca.dto.accounting.fixedassets.FixedAssetResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.FixedAssetCategoryRepository;
import com.virtualca.repository.accounting.FixedAssetRepository;
import com.virtualca.repository.accounting.SupplierRepository;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FixedAssetServicesTest {

    @Mock
    private FixedAssetCategoryRepository categoryRepository;
    @Mock
    private FixedAssetRepository assetRepository;
    @Mock
    private ChartOfAccountRepository accountRepository;
    @Mock
    private SupplierRepository supplierRepository;
    @Mock
    private AuditLogService auditLogService;

    private FixedAssetCategoryService categoryService;
    private FixedAssetService assetService;

    private UUID orgId;
    private UUID otherOrgId;
    private UUID actorId;
    private UUID assetAccId;
    private UUID accumAccId;
    private UUID expAccId;
    private UUID dispAccId;

    @BeforeEach
    void setUp() {
        categoryService = new FixedAssetCategoryService(categoryRepository, assetRepository, accountRepository, auditLogService);
        assetService = new FixedAssetService(assetRepository, categoryRepository, supplierRepository, auditLogService);

        orgId = UUID.randomUUID();
        otherOrgId = UUID.randomUUID();
        actorId = UUID.randomUUID();
        assetAccId = UUID.randomUUID();
        accumAccId = UUID.randomUUID();
        expAccId = UUID.randomUUID();
        dispAccId = UUID.randomUUID();
    }

    @Test
    void createCategory_validatesAccountsSavesAndLogsAudit() {
        FixedAssetCategoryRequest req = validCategoryRequest("IT-EQ", "IT Equipment");
        mockValidAccounts(orgId);
        when(categoryRepository.existsByOrganizationIdAndCodeIgnoreCase(orgId, "IT-EQ")).thenReturn(false);
        when(categoryRepository.saveAndFlush(any(FixedAssetCategory.class))).thenAnswer(inv -> {
            FixedAssetCategory c = inv.getArgument(0);
            c.setId(UUID.randomUUID());
            c.setVersion(0L);
            return c;
        });

        FixedAssetCategoryResponse res = categoryService.createCategory(orgId, req, actorId, "owner@org.com");

        assertNotNull(res.getId());
        assertEquals("IT-EQ", res.getCode());
        assertEquals("IT Equipment", res.getName());
        assertEquals(DepreciationMethod.SLM, res.getDefaultMethod());
        assertEquals(36, res.getDefaultUsefulLifeMonths());
        assertEquals(new BigDecimal("5.0000"), res.getDefaultResidualPercent());
        assertTrue(res.isActive());
        verify(auditLogService).logEvent(eq(orgId), eq(actorId), eq("owner@org.com"),
                eq("FIXED_ASSET_CATEGORY_CREATED"), contains("IT-EQ"));
    }

    @Test
    void createCategory_rejectsDuplicateCode() {
        FixedAssetCategoryRequest req = validCategoryRequest("it-eq", "IT Equipment");
        when(categoryRepository.existsByOrganizationIdAndCodeIgnoreCase(orgId, "IT-EQ")).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> categoryService.createCategory(orgId, req, actorId, "owner@org.com"));
        verify(categoryRepository, never()).saveAndFlush(any());
    }

    @Test
    void createCategory_rejectsCrossOrgOrWrongAccountTypes() {
        FixedAssetCategoryRequest req = validCategoryRequest("PLANT", "Plant & Machinery");
        ChartOfAccount wrongOrgAcc = account(assetAccId, otherOrgId, AccountType.ASSET, "Plant", true);
        when(accountRepository.findById(assetAccId)).thenReturn(Optional.of(wrongOrgAcc));
        when(categoryRepository.existsByOrganizationIdAndCodeIgnoreCase(orgId, "PLANT")).thenReturn(false);

        assertThrows(ResourceNotFoundException.class,
                () -> categoryService.createCategory(orgId, req, actorId, "owner@org.com"));

        ChartOfAccount liabilityAcc = account(assetAccId, orgId, AccountType.LIABILITY, "Payable", true);
        when(accountRepository.findById(assetAccId)).thenReturn(Optional.of(liabilityAcc));

        assertThrows(IllegalArgumentException.class,
                () -> categoryService.createCategory(orgId, req, actorId, "owner@org.com"));
    }

    @Test
    void updateCategory_blocksGlChangeOrDeactivationWhenReferenced() {
        UUID catId = UUID.randomUUID();
        FixedAssetCategory existing = new FixedAssetCategory();
        existing.setId(catId);
        existing.setOrganizationId(orgId);
        existing.setCode("FURN");
        existing.setName("Furniture");
        existing.setDefaultMethod(DepreciationMethod.SLM);
        existing.setDefaultUsefulLifeMonths(60);
        existing.setDefaultResidualPercent(new BigDecimal("5.0000"));
        existing.setAssetAccountId(assetAccId);
        existing.setAccumDeprAccountId(accumAccId);
        existing.setDeprExpenseAccountId(expAccId);
        existing.setDisposalGainLossAccountId(dispAccId);
        existing.setActive(true);
        existing.setVersion(1L);

        when(categoryRepository.findByIdAndOrganizationIdForUpdate(catId, orgId)).thenReturn(Optional.of(existing));
        when(categoryRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(orgId, "FURN", catId)).thenReturn(false);
        mockValidAccounts(orgId);
        when(assetRepository.existsByOrganizationIdAndCategoryId(orgId, catId)).thenReturn(true);

        // Changing assetAccountId while referenced -> IllegalStateException
        FixedAssetCategoryRequest changeGlReq = validCategoryRequest("FURN", "Furniture Updated");
        UUID newAssetAccId = UUID.randomUUID();
        changeGlReq.setAssetAccountId(newAssetAccId);
        when(accountRepository.findById(newAssetAccId))
                .thenReturn(Optional.of(account(newAssetAccId, orgId, AccountType.ASSET, "New Asset", true)));

        assertThrows(IllegalStateException.class,
                () -> categoryService.updateCategory(orgId, catId, changeGlReq, actorId, "owner@org.com"));

        // Deactivating while referenced -> IllegalStateException
        FixedAssetCategoryRequest deactivateReq = validCategoryRequest("FURN", "Furniture");
        deactivateReq.setIsActive(false);
        assertThrows(IllegalStateException.class,
                () -> categoryService.updateCategory(orgId, catId, deactivateReq, actorId, "owner@org.com"));

        // Version mismatch -> OptimisticLockingFailureException
        FixedAssetCategoryRequest staleReq = validCategoryRequest("FURN", "Furniture");
        staleReq.setVersion(0L);
        assertThrows(OptimisticLockingFailureException.class,
                () -> categoryService.updateCategory(orgId, catId, staleReq, actorId, "owner@org.com"));
    }

    @Test
    void createAsset_calculatesDefaultResidualForcesZeroAccumDeprAndDraftStatus() {
        UUID catId = UUID.randomUUID();
        FixedAssetCategory cat = new FixedAssetCategory();
        cat.setId(catId);
        cat.setOrganizationId(orgId);
        cat.setCode("IT-EQ");
        cat.setName("IT Equipment");
        cat.setDefaultMethod(DepreciationMethod.SLM);
        cat.setDefaultUsefulLifeMonths(36);
        cat.setDefaultResidualPercent(new BigDecimal("10.0000"));
        cat.setActive(true);

        when(assetRepository.existsByOrganizationIdAndAssetCodeIgnoreCase(orgId, "FA-001")).thenReturn(false);
        when(categoryRepository.findByIdAndOrganizationId(catId, orgId)).thenReturn(Optional.of(cat));
        when(categoryRepository.findAllById(anyIterable())).thenReturn(List.of(cat));
        when(assetRepository.saveAndFlush(any(FixedAsset.class))).thenAnswer(inv -> {
            FixedAsset a = inv.getArgument(0);
            a.setId(UUID.randomUUID());
            a.setVersion(0L);
            return a;
        });

        FixedAssetRequest req = new FixedAssetRequest();
        req.setCategoryId(catId);
        req.setAssetCode("fa-001");
        req.setName("MacBook Pro");
        req.setAcquisitionDate(LocalDate.of(2026, 4, 1));
        req.setCost(new BigDecimal("100000"));

        FixedAssetResponse res = assetService.createAsset(orgId, req, actorId, "admin@org.com");

        assertEquals("FA-001", res.getAssetCode());
        assertEquals(new BigDecimal("100000.0000"), res.getCost());
        assertEquals(new BigDecimal("10000.0000"), res.getResidualValue());
        assertEquals(new BigDecimal("0.0000"), res.getAccumulatedDepreciation());
        assertEquals(new BigDecimal("100000.0000"), res.getNetBookValue());
        assertEquals(FixedAssetStatus.DRAFT, res.getStatus());
        assertEquals(DepreciationMethod.SLM, res.getDepreciationMethod());
        assertEquals(36, res.getUsefulLifeMonths());
        verify(auditLogService).logEvent(eq(orgId), eq(actorId), eq("admin@org.com"),
                eq("FIXED_ASSET_CREATED"), contains("FA-001"));
    }

    @Test
    void createAsset_rejectsInvalidFinancialParametersAndInactiveCategory() {
        UUID catId = UUID.randomUUID();
        FixedAssetCategory cat = new FixedAssetCategory();
        cat.setId(catId);
        cat.setOrganizationId(orgId);
        cat.setCode("IT-EQ");
        cat.setName("IT Equipment");
        cat.setDefaultMethod(DepreciationMethod.WDV);
        cat.setDefaultUsefulLifeMonths(36);
        cat.setDefaultResidualPercent(new BigDecimal("5.0000"));
        cat.setActive(true);

        when(assetRepository.existsByOrganizationIdAndAssetCodeIgnoreCase(orgId, "FA-BAD")).thenReturn(false);
        when(categoryRepository.findByIdAndOrganizationId(catId, orgId)).thenReturn(Optional.of(cat));

        // Residual > Cost
        FixedAssetRequest badResidual = new FixedAssetRequest();
        badResidual.setCategoryId(catId);
        badResidual.setAssetCode("FA-BAD");
        badResidual.setName("Invalid Asset");
        badResidual.setAcquisitionDate(LocalDate.of(2026, 4, 1));
        badResidual.setCost(new BigDecimal("1000"));
        badResidual.setResidualValue(new BigDecimal("1001"));
        assertThrows(IllegalArgumentException.class,
                () -> assetService.createAsset(orgId, badResidual, actorId, "admin@org.com"));

        // Invalid WDV annual rate (> 100)
        FixedAssetRequest badWdvRate = new FixedAssetRequest();
        badWdvRate.setCategoryId(catId);
        badWdvRate.setAssetCode("FA-BAD");
        badWdvRate.setName("Invalid WDV Asset");
        badWdvRate.setAcquisitionDate(LocalDate.of(2026, 4, 1));
        badWdvRate.setCost(new BigDecimal("10000"));
        badWdvRate.setResidualValue(new BigDecimal("500"));
        badWdvRate.setWdvAnnualRate(new BigDecimal("120"));
        assertThrows(IllegalArgumentException.class,
                () -> assetService.createAsset(orgId, badWdvRate, actorId, "admin@org.com"));

        // Non-positive useful life
        FixedAssetRequest badLife = new FixedAssetRequest();
        badLife.setCategoryId(catId);
        badLife.setAssetCode("FA-BAD");
        badLife.setName("Invalid Life Asset");
        badLife.setAcquisitionDate(LocalDate.of(2026, 4, 1));
        badLife.setCost(new BigDecimal("10000"));
        badLife.setResidualValue(new BigDecimal("500"));
        badLife.setUsefulLifeMonths(0);
        assertThrows(IllegalArgumentException.class,
                () -> assetService.createAsset(orgId, badLife, actorId, "admin@org.com"));

        // Inactive category
        cat.setActive(false);
        assertThrows(IllegalStateException.class,
                () -> assetService.createAsset(orgId, badWdvRate, actorId, "admin@org.com"));
    }

    @Test
    void updateAsset_blocksNonDraftAndOptimisticVersionMismatch() {
        UUID assetId = UUID.randomUUID();
        UUID catId = UUID.randomUUID();
        FixedAsset existing = new FixedAsset();
        existing.setId(assetId);
        existing.setOrganizationId(orgId);
        existing.setCategoryId(catId);
        existing.setAssetCode("FA-002");
        existing.setStatus(FixedAssetStatus.ACTIVE);
        existing.setVersion(2L);

        when(assetRepository.findByIdAndOrganizationIdForUpdate(assetId, orgId)).thenReturn(Optional.of(existing));

        FixedAssetRequest req = new FixedAssetRequest();
        req.setCategoryId(catId);
        req.setAssetCode("FA-002");
        req.setName("Server");
        req.setAcquisitionDate(LocalDate.of(2026, 4, 1));
        req.setCost(new BigDecimal("50000"));
        req.setVersion(2L);

        assertThrows(IllegalStateException.class,
                () -> assetService.updateAsset(orgId, assetId, req, actorId, "admin@org.com"));

        req.setVersion(1L);
        assertThrows(OptimisticLockingFailureException.class,
                () -> assetService.updateAsset(orgId, assetId, req, actorId, "admin@org.com"));
    }

    private FixedAssetCategoryRequest validCategoryRequest(String code, String name) {
        FixedAssetCategoryRequest req = new FixedAssetCategoryRequest();
        req.setCode(code);
        req.setName(name);
        req.setDefaultMethod(DepreciationMethod.SLM);
        req.setDefaultUsefulLifeMonths(36);
        req.setDefaultResidualPercent(new BigDecimal("5.0000"));
        req.setAssetAccountId(assetAccId);
        req.setAccumDeprAccountId(accumAccId);
        req.setDeprExpenseAccountId(expAccId);
        req.setDisposalGainLossAccountId(dispAccId);
        return req;
    }

    private void mockValidAccounts(UUID targetOrgId) {
        when(accountRepository.findById(assetAccId))
                .thenReturn(Optional.of(account(assetAccId, targetOrgId, AccountType.ASSET, "Fixed Assets", true)));
        when(accountRepository.findById(accumAccId))
                .thenReturn(Optional.of(account(accumAccId, targetOrgId, AccountType.ASSET, "Accumulated Depr", true)));
        when(accountRepository.findById(expAccId))
                .thenReturn(Optional.of(account(expAccId, targetOrgId, AccountType.EXPENSE, "Depreciation Exp", true)));
        when(accountRepository.findById(dispAccId))
                .thenReturn(Optional.of(account(dispAccId, targetOrgId, AccountType.EXPENSE, "Disposal Loss", true)));
    }

    private ChartOfAccount account(UUID id, UUID orgId, AccountType type, String name, boolean active) {
        ChartOfAccount a = ChartOfAccount.builder()
                .organizationId(orgId)
                .accountCode("1000")
                .accountName(name)
                .accountType(type)
                .normalBalance(type == AccountType.ASSET || type == AccountType.EXPENSE
                        ? NormalBalance.DEBIT : NormalBalance.CREDIT)
                .isActive(active)
                .build();
        a.setId(id);
        return a;
    }
}
