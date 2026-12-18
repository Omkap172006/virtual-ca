package com.virtualca.service.hr;

import com.virtualca.dto.hr.PayrollTaxConfigRequest;
import com.virtualca.dto.hr.TaxSlabDto;
import com.virtualca.model.hr.*;
import com.virtualca.repository.hr.PayrollTaxConfigRepository;
import com.virtualca.repository.hr.PayrollTaxRuleRepository;
import com.virtualca.repository.hr.PayrollTaxSlabRepository;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class PayrollTdsCalculationUnitTest {

    private final PayrollTdsCalculationEngine engine = new PayrollTdsCalculationEngine();

    @Mock private PayrollTaxConfigRepository cfgRepo;
    @Mock private PayrollTaxSlabRepository slabRepo;
    @Mock private PayrollTaxRuleRepository ruleRepo;
    @Mock private AuditLogService auditLogService;

    private PayrollTaxConfig sampleConfig(TaxRegime regime, BigDecimal stdDed, boolean rebate, BigDecimal rebLimit, BigDecimal rebMax) {
        PayrollTaxConfig c = new PayrollTaxConfig();
        c.setId(UUID.randomUUID());
        c.setOrganizationId(UUID.randomUUID());
        c.setFinancialYear("2026-27");
        c.setRegime(regime);
        c.setConfigVersion(1);
        c.setStatus(TaxConfigStatus.ACTIVE);
        c.setStandardDeduction(stdDed);
        c.setRebateEnabled(rebate);
        c.setRebateIncomeLimit(rebLimit);
        c.setRebateMaxAmount(rebMax);
        c.setCessRatePercent(new BigDecimal("4"));
        c.setRoundingMode("HALF_UP");
        c.setRoundingScale(0);
        c.setSampleConfig(true);
        return c;
    }

    private PayrollTaxSlab slab(String low, String high, String rate, int order) {
        PayrollTaxSlab s = new PayrollTaxSlab();
        s.setLowerBound(new BigDecimal(low));
        s.setUpperBound(high != null ? new BigDecimal(high) : null);
        s.setTaxRatePercent(new BigDecimal(rate));
        s.setDisplayOrder(order);
        return s;
    }

    private PayrollTaxRule rule(TaxRuleType type, String code, String limit, String from, String to, String rate) {
        PayrollTaxRule r = new PayrollTaxRule();
        r.setRuleType(type);
        r.setCategoryCode(code);
        r.setMaxLimitAmount(limit != null ? new BigDecimal(limit) : null);
        r.setThresholdFrom(from != null ? new BigDecimal(from) : null);
        r.setThresholdTo(to != null ? new BigDecimal(to) : null);
        r.setRatePercent(rate != null ? new BigDecimal(rate) : null);
        return r;
    }

    @Test
    void calculatesOldRegimeWithApprovedDeclarationsOnlyAndMonthlyTds() {
        PayrollTaxConfig cfg = sampleConfig(TaxRegime.OLD_REGIME, new BigDecimal("50000"), true, new BigDecimal("500000"), new BigDecimal("12500"));
        List<PayrollTaxSlab> slabs = List.of(
                slab("0", "250000", "0", 1),
                slab("250000", "500000", "5", 2),
                slab("500000", "1000000", "20", 3),
                slab("1000000", null, "30", 4)
        );
        List<PayrollTaxRule> rules = List.of(
                rule(TaxRuleType.DEDUCTION_LIMIT, "80C", "150000", null, null, null)
        );

        EmployeeTaxDeclaration approved80C = new EmployeeTaxDeclaration();
        approved80C.setCategoryCode("80C");
        approved80C.setCategoryType(TaxDeclarationCategoryType.DEDUCTION);
        approved80C.setDeclaredAmount(new BigDecimal("200000"));
        approved80C.setApprovedAmount(new BigDecimal("200000"));
        approved80C.setStatus(TaxDeclarationStatus.APPROVED);

        EmployeeTaxDeclaration unapproved80D = new EmployeeTaxDeclaration();
        unapproved80D.setCategoryCode("80D");
        unapproved80D.setCategoryType(TaxDeclarationCategoryType.DEDUCTION);
        unapproved80D.setDeclaredAmount(new BigDecimal("25000"));
        unapproved80D.setStatus(TaxDeclarationStatus.SUBMITTED); // must be ignored

        // Gross 12,00,000 - StdDed 50,000 - 80C capped at 1,50,000 = 10,00,000 taxable
        // Slab tax: 2.5L*0 + 2.5L*5% (12,500) + 5L*20% (1,00,000) = 1,12,500; + 4% cess (4,500) = 1,17,000
        PayrollTdsCalculationEngine.TaxCalculationResult res = engine.calculate(
                new PayrollTdsCalculationEngine.TaxCalculationInput(
                        cfg, slabs, rules, new BigDecimal("1200000"), List.of(approved80C, unapproved80D),
                        new BigDecimal("17000"), 10
                )
        );

        assertEquals(new BigDecimal("150000.0000"), res.eligibleDeductions());
        assertEquals(new BigDecimal("1000000.0000"), res.taxableIncome());
        assertEquals(new BigDecimal("112500.0000"), res.taxBeforeRebate());
        assertEquals(new BigDecimal("4500.0000"), res.cessAmount());
        assertEquals(new BigDecimal("117000.0000"), res.annualEstimatedTax());
        assertEquals(new BigDecimal("100000.0000"), res.remainingEstimatedTax());
        assertEquals(new BigDecimal("10000.0000"), res.suggestedMonthlyTds());
    }

    @Test
    void calculatesNewRegimeWithRebateAndPreviousEmployerIncomeAndTds() {
        PayrollTaxConfig cfg = sampleConfig(TaxRegime.NEW_REGIME, new BigDecimal("75000"), true, new BigDecimal("700000"), new BigDecimal("25000"));
        List<PayrollTaxSlab> slabs = List.of(
                slab("0", "300000", "0", 1),
                slab("300000", "700000", "5", 2),
                slab("700000", null, "10", 3)
        );

        // Gross 7,50,000 - StdDed 75,000 = 6,75,000 <= 7,00,000 -> Rebate wipes out tax!
        PayrollTdsCalculationEngine.TaxCalculationResult zeroTax = engine.calculate(
                new PayrollTdsCalculationEngine.TaxCalculationInput(
                        cfg, slabs, List.of(), new BigDecimal("750000"), List.of(), BigDecimal.ZERO, 12
                )
        );
        assertEquals(BigDecimal.ZERO.setScale(4), zeroTax.annualEstimatedTax());
        assertEquals(BigDecimal.ZERO.setScale(4), zeroTax.suggestedMonthlyTds());

        // Add Previous Employer income 2,50,000 & TDS 10,000 -> Gross 10,00,000 - 75,000 = 9,25,000 (above rebate limit)
        EmployeeTaxDeclaration prevEmp = new EmployeeTaxDeclaration();
        prevEmp.setCategoryCode("PREV_EMP");
        prevEmp.setCategoryType(TaxDeclarationCategoryType.PREVIOUS_EMPLOYER);
        prevEmp.setDeclaredAmount(new BigDecimal("250000"));
        prevEmp.setApprovedAmount(new BigDecimal("250000"));
        prevEmp.setPreviousEmployerTds(new BigDecimal("10000"));
        prevEmp.setStatus(TaxDeclarationStatus.APPROVED);

        PayrollTdsCalculationEngine.TaxCalculationResult withPrev = engine.calculate(
                new PayrollTdsCalculationEngine.TaxCalculationInput(
                        cfg, slabs, List.of(), new BigDecimal("750000"), List.of(prevEmp), BigDecimal.ZERO, 5
                )
        );
        // 4L*5% (20,000) + 2.25L*10% (22,500) = 42,500; + 4% cess (1,700) = 44,200; - 10,000 prev TDS = 34,200 / 5 = 6,840
        assertEquals(new BigDecimal("44200.0000"), withPrev.annualEstimatedTax());
        assertEquals(new BigDecimal("10000.0000"), withPrev.tdsAlreadyDeducted());
        assertEquals(new BigDecimal("6840.0000"), withPrev.suggestedMonthlyTds());
    }

    @Test
    void calculatesSurchargeWithMarginalRelief() {
        PayrollTaxConfig cfg = sampleConfig(TaxRegime.NEW_REGIME, BigDecimal.ZERO, false, null, null);
        cfg.setSurchargeEnabled(true);
        cfg.setMarginalReliefEnabled(true);

        List<PayrollTaxSlab> slabs = List.of(
                slab("0", "5000000", "30", 1),
                slab("5000000", null, "30", 2)
        );
        List<PayrollTaxRule> rules = List.of(
                rule(TaxRuleType.SURCHARGE_SLAB, "SUR_50L", null, "5000000", "10000000", "10")
        );

        // Income 50,10,000: base tax = 15,03,000; 10% surcharge = 1,50,300; total = 16,53,300
        // Tax at 50,00,000 = 15,00,000 + excess 10,000 = 15,10,000 max allowed -> marginal relief = 1,43,300
        PayrollTdsCalculationEngine.TaxCalculationResult res = engine.calculate(
                new PayrollTdsCalculationEngine.TaxCalculationInput(
                        cfg, slabs, rules, new BigDecimal("5010000"), List.of(), BigDecimal.ZERO, 12
                )
        );
        assertEquals(new BigDecimal("150300.0000"), res.surchargeAmount());
        assertEquals(new BigDecimal("143300.0000"), res.marginalReliefAmount());
    }

    @Test
    void rejectsMissingUnsupportedConfigAndOverlappingSlabs() {
        assertThrows(IllegalArgumentException.class, () ->
                engine.calculate(new PayrollTdsCalculationEngine.TaxCalculationInput(
                        null, List.of(), List.of(), new BigDecimal("500000"), List.of(), BigDecimal.ZERO, 12)));

        PayrollTaxConfig unsupported = sampleConfig(TaxRegime.NEW_REGIME, BigDecimal.ZERO, false, null, null);
        unsupported.setUnsupportedRuleFlag(true);
        unsupported.setUnsupportedRuleNote("Special exemption unsupported");
        assertThrows(IllegalStateException.class, () ->
                engine.calculate(new PayrollTdsCalculationEngine.TaxCalculationInput(
                        unsupported, List.of(slab("0", null, "10", 1)), List.of(), new BigDecimal("500000"), List.of(), BigDecimal.ZERO, 12)));

        PayrollTaxConfigService cfgService = new PayrollTaxConfigService(cfgRepo, slabRepo, ruleRepo, auditLogService);
        PayrollTaxConfigRequest req = new PayrollTaxConfigRequest();
        req.setFinancialYear("2026-27");
        req.setRegime(TaxRegime.NEW_REGIME);
        req.setEffectiveStartDate(LocalDate.of(2026, 4, 1));
        req.setEffectiveEndDate(LocalDate.of(2027, 3, 31));
        TaxSlabDto s1 = new TaxSlabDto(); s1.setLowerBound(BigDecimal.ZERO); s1.setUpperBound(new BigDecimal("300000")); s1.setTaxRatePercent(BigDecimal.ZERO);
        TaxSlabDto s2 = new TaxSlabDto(); s2.setLowerBound(new BigDecimal("250000")); s2.setUpperBound(null); s2.setTaxRatePercent(new BigDecimal("5"));
        req.setSlabs(List.of(s1, s2));

        assertThrows(IllegalArgumentException.class,
                () -> cfgService.createDraft(UUID.randomUUID(), req, UUID.randomUUID(), "owner@test.in"));
    }
}
