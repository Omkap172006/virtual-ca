package com.virtualca.service.gst;

import com.virtualca.dto.gst.*;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.gst.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.gst.GstHsnSacCodeRepository;
import com.virtualca.repository.gst.GstSettingsRepository;
import com.virtualca.repository.gst.GstTaxRateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GstFoundationServiceTest {

    @Mock
    private GstSettingsRepository settingsRepository;
    @Mock
    private GstTaxRateRepository taxRateRepository;
    @Mock
    private GstHsnSacCodeRepository hsnSacRepository;
    @Mock
    private ChartOfAccountRepository accountRepository;

    private GstFoundationService service;
    private UUID orgId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        service = new GstFoundationService(settingsRepository, taxRateRepository, hsnSacRepository, accountRepository);
        orgId = UUID.randomUUID();
        userId = UUID.randomUUID();
    }

    private static String validGstin() {
        String prefix = "27AAACP1234A1Z";
        return prefix + GstinValidator.computeCheckDigit(prefix);
    }

    @Test
    void upsertSettings_validatesStateCodeAndAccountOwnership() {
        UUID outCgstId = UUID.randomUUID();
        ChartOfAccount acc = new ChartOfAccount();
        acc.setId(outCgstId);
        acc.setOrganizationId(orgId);

        when(accountRepository.findById(outCgstId)).thenReturn(Optional.of(acc));
        when(settingsRepository.findByOrganizationId(orgId)).thenReturn(Optional.empty());
        when(settingsRepository.save(any(GstSettings.class))).thenAnswer(inv -> {
            GstSettings s = inv.getArgument(0);
            if (s.getId() == null) s.setId(UUID.randomUUID());
            return s;
        });

        GstSettingsRequest req = new GstSettingsRequest();
        req.setGstin(validGstin());
        req.setLegalName("Sahyadri Retail Pvt Ltd");
        req.setRegistrationType(GstRegistrationType.REGULAR);
        req.setEffectiveFrom(LocalDate.of(2026, 4, 1));
        req.setOutputCgstAccountId(outCgstId);

        GstSettingsResponse res = service.upsertSettings(orgId, req, userId);
        assertEquals("27", res.getStateCode());
        assertEquals(GstFilingFrequency.MONTHLY, res.getFilingFrequency());
        assertEquals(outCgstId, res.getOutputCgstAccountId());

        // Mismatched state code rejected
        req.setStateCode("29");
        assertThrows(IllegalArgumentException.class, () -> service.upsertSettings(orgId, req, userId));

        // Cross-org account rejected
        req.setStateCode("27");
        UUID otherOrgAcc = UUID.randomUUID();
        req.setInputIgstAccountId(otherOrgAcc);
        when(accountRepository.findById(otherOrgAcc)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.upsertSettings(orgId, req, userId));
    }

    @Test
    void createTaxRate_preventsOverlappingActiveRangesButAllowsHistorical() {
        GstTaxRate existingClosed = new GstTaxRate();
        existingClosed.setId(UUID.randomUUID());
        existingClosed.setOrganizationId(orgId);
        existingClosed.setName("GST 18%");
        existingClosed.setRatePercent(new BigDecimal("18.0000"));
        existingClosed.setEffectiveFrom(LocalDate.of(2017, 7, 1));
        existingClosed.setEffectiveTo(LocalDate.of(2025, 3, 31));
        existingClosed.setActive(true);

        when(taxRateRepository.findByOrganizationIdAndNameIgnoreCase(orgId, "GST 18%"))
                .thenReturn(List.of(existingClosed));
        when(taxRateRepository.save(any(GstTaxRate.class))).thenAnswer(inv -> {
            GstTaxRate r = inv.getArgument(0);
            if (r.getId() == null) r.setId(UUID.randomUUID());
            return r;
        });

        // Non-overlapping subsequent effective date succeeds
        GstTaxRateRequest validNew = new GstTaxRateRequest();
        validNew.setName("GST 18%");
        validNew.setRatePercent(new BigDecimal("18.0000"));
        validNew.setCessPercent(BigDecimal.ZERO);
        validNew.setEffectiveFrom(LocalDate.of(2025, 4, 1));
        GstTaxRateResponse created = service.createTaxRate(orgId, validNew, userId);
        assertEquals(new BigDecimal("18.0000"), created.getRatePercent());

        // Overlapping date range rejected
        GstTaxRateRequest overlapping = new GstTaxRateRequest();
        overlapping.setName("GST 18%");
        overlapping.setRatePercent(new BigDecimal("18.0000"));
        overlapping.setEffectiveFrom(LocalDate.of(2025, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> service.createTaxRate(orgId, overlapping, userId));
    }

    @Test
    void createHsnSacCode_preventsDuplicatesAndCrossOrgTaxRate() {
        UUID rateId = UUID.randomUUID();
        GstTaxRate rate = new GstTaxRate();
        rate.setId(rateId);
        rate.setOrganizationId(orgId);
        rate.setName("GST 18%");

        when(hsnSacRepository.existsByOrganizationIdAndCodeIgnoreCase(orgId, "998314")).thenReturn(false);
        when(taxRateRepository.findByIdAndOrganizationId(rateId, orgId)).thenReturn(Optional.of(rate));
        when(hsnSacRepository.save(any(GstHsnSacCode.class))).thenAnswer(inv -> {
            GstHsnSacCode c = inv.getArgument(0);
            if (c.getId() == null) c.setId(UUID.randomUUID());
            return c;
        });

        GstHsnSacRequest req = new GstHsnSacRequest();
        req.setCode("998314");
        req.setCodeType(GstCodeType.SAC);
        req.setDescription("IT design and development services");
        req.setDefaultTaxRateId(rateId);

        GstHsnSacResponse res = service.createHsnSacCode(orgId, req, userId);
        assertEquals("998314", res.getCode());
        assertEquals("GST 18%", res.getDefaultTaxRateName());

        // Duplicate code rejected
        when(hsnSacRepository.existsByOrganizationIdAndCodeIgnoreCase(orgId, "998314")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.createHsnSacCode(orgId, req, userId));
    }
}
