package com.virtualca.service.hr;

import com.virtualca.model.hr.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Component
public class PayrollTdsCalculationEngine {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public record TaxCalculationInput(
            PayrollTaxConfig config,
            List<PayrollTaxSlab> slabs,
            List<PayrollTaxRule> rules,
            BigDecimal projectedAnnualGross,
            List<EmployeeTaxDeclaration> approvedDeclarations,
            BigDecimal tdsAlreadyDeductedInOrg,
            int remainingPeriods
    ) {}

    public record TaxCalculationResult(
            BigDecimal projectedAnnualGross,
            BigDecimal projectedTaxableSalary,
            BigDecimal exemptions,
            BigDecimal eligibleDeductions,
            BigDecimal taxableIncome,
            BigDecimal taxBeforeRebate,
            BigDecimal rebateAmount,
            BigDecimal surchargeAmount,
            BigDecimal marginalReliefAmount,
            BigDecimal cessAmount,
            BigDecimal annualEstimatedTax,
            BigDecimal tdsAlreadyDeducted,
            BigDecimal remainingEstimatedTax,
            int remainingPeriods,
            BigDecimal suggestedMonthlyTds
    ) {}

    public TaxCalculationResult calculate(TaxCalculationInput input) {
        PayrollTaxConfig cfg = input.config();
        if (cfg == null) {
            throw new IllegalArgumentException("Active tax configuration is missing for the selected financial year and regime");
        }
        if (cfg.getStatus() != TaxConfigStatus.ACTIVE) {
            throw new IllegalStateException("Tax configuration must be ACTIVE (current: " + cfg.getStatus() + ")");
        }
        if (cfg.isUnsupportedRuleFlag()) {
            throw new IllegalStateException("Tax configuration marks an unsupported statutory rule: "
                    + (cfg.getUnsupportedRuleNote() != null ? cfg.getUnsupportedRuleNote() : "Manual review required"));
        }
        if (input.slabs() == null || input.slabs().isEmpty()) {
            throw new IllegalArgumentException("Tax configuration has no tax slabs defined");
        }
        if (input.remainingPeriods() < 1) {
            throw new IllegalArgumentException("Remaining payroll periods must be at least 1");
        }

        RoundingMode roundingMode = RoundingMode.valueOf(cfg.getRoundingMode());
        BigDecimal grossSalary = nonNeg(input.projectedAnnualGross());

        // Aggregate approved declarations by category code and type
        BigDecimal otherIncome = BigDecimal.ZERO;
        BigDecimal prevEmployerTds = BigDecimal.ZERO;
        Map<String, BigDecimal> exemptionDeclaredByCat = new LinkedHashMap<>();
        Map<String, BigDecimal> deductionDeclaredByCat = new LinkedHashMap<>();

        if (input.approvedDeclarations() != null) {
            for (EmployeeTaxDeclaration d : input.approvedDeclarations()) {
                if (d.getStatus() != TaxDeclarationStatus.APPROVED) {
                    continue;
                }
                BigDecimal amt = d.getApprovedAmount() != null ? d.getApprovedAmount() : d.getDeclaredAmount();
                amt = nonNeg(amt);
                switch (d.getCategoryType()) {
                    case EXEMPTION -> exemptionDeclaredByCat.merge(d.getCategoryCode(), amt, BigDecimal::add);
                    case DEDUCTION -> deductionDeclaredByCat.merge(d.getCategoryCode(), amt, BigDecimal::add);
                    case PREVIOUS_EMPLOYER -> {
                        grossSalary = grossSalary.add(amt);
                        if (d.getPreviousEmployerTds() != null) {
                            prevEmployerTds = prevEmployerTds.add(nonNeg(d.getPreviousEmployerTds()));
                        }
                    }
                    case OTHER_INCOME -> otherIncome = otherIncome.add(amt);
                }
            }
        }

        // Apply configured exemption & deduction category limits
        Map<String, BigDecimal> exemptionLimits = new HashMap<>();
        Map<String, BigDecimal> deductionLimits = new HashMap<>();
        List<PayrollTaxRule> surchargeSlabs = new ArrayList<>();

        if (input.rules() != null) {
            for (PayrollTaxRule r : input.rules()) {
                switch (r.getRuleType()) {
                    case EXEMPTION_LIMIT -> exemptionLimits.put(r.getCategoryCode(), r.getMaxLimitAmount());
                    case DEDUCTION_LIMIT -> deductionLimits.put(r.getCategoryCode(), r.getMaxLimitAmount());
                    case SURCHARGE_SLAB -> surchargeSlabs.add(r);
                }
            }
        }

        BigDecimal totalExemptions = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> e : exemptionDeclaredByCat.entrySet()) {
            if (exemptionLimits.containsKey(e.getKey())) {
                BigDecimal limit = exemptionLimits.get(e.getKey());
                BigDecimal allowed = (limit != null) ? e.getValue().min(limit) : e.getValue();
                totalExemptions = totalExemptions.add(allowed);
            }
        }
        totalExemptions = totalExemptions.min(grossSalary);

        BigDecimal stdDed = nonNeg(cfg.getStandardDeduction());
        BigDecimal afterExemptions = grossSalary.subtract(totalExemptions);
        BigDecimal appliedStdDed = stdDed.min(afterExemptions);
        BigDecimal projectedTaxableSalary = afterExemptions.subtract(appliedStdDed).add(otherIncome);

        BigDecimal totalDeductions = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> e : deductionDeclaredByCat.entrySet()) {
            if (deductionLimits.containsKey(e.getKey())) {
                BigDecimal limit = deductionLimits.get(e.getKey());
                BigDecimal allowed = (limit != null) ? e.getValue().min(limit) : e.getValue();
                totalDeductions = totalDeductions.add(allowed);
            }
        }
        totalDeductions = totalDeductions.min(projectedTaxableSalary);

        BigDecimal taxableIncome = projectedTaxableSalary.subtract(totalDeductions).max(BigDecimal.ZERO);

        List<PayrollTaxSlab> sortedSlabs = input.slabs().stream()
                .sorted(Comparator.comparing(PayrollTaxSlab::getLowerBound))
                .toList();

        BigDecimal taxBeforeRebate = computeSlabTax(taxableIncome, sortedSlabs);

        BigDecimal rebate = BigDecimal.ZERO;
        if (cfg.isRebateEnabled() && cfg.getRebateIncomeLimit() != null && cfg.getRebateMaxAmount() != null) {
            if (taxableIncome.compareTo(cfg.getRebateIncomeLimit()) <= 0) {
                rebate = taxBeforeRebate.min(cfg.getRebateMaxAmount());
            }
        }
        BigDecimal taxAfterRebate = taxBeforeRebate.subtract(rebate).max(BigDecimal.ZERO);

        BigDecimal surcharge = BigDecimal.ZERO;
        BigDecimal marginalRelief = BigDecimal.ZERO;
        if (cfg.isSurchargeEnabled() && !surchargeSlabs.isEmpty() && taxAfterRebate.compareTo(BigDecimal.ZERO) > 0) {
            surchargeSlabs.sort(Comparator.comparing(r -> nonNeg(r.getThresholdFrom())));
            PayrollTaxRule matchedTier = null;
            for (PayrollTaxRule tier : surchargeSlabs) {
                BigDecimal from = nonNeg(tier.getThresholdFrom());
                BigDecimal to = tier.getThresholdTo();
                if (taxableIncome.compareTo(from) > 0 && (to == null || taxableIncome.compareTo(to) <= 0)) {
                    matchedTier = tier;
                }
            }
            if (matchedTier != null && matchedTier.getRatePercent() != null) {
                surcharge = taxAfterRebate.multiply(matchedTier.getRatePercent()).divide(HUNDRED, 4, roundingMode);
                if (cfg.isMarginalReliefEnabled()) {
                    BigDecimal threshold = nonNeg(matchedTier.getThresholdFrom());
                    BigDecimal taxAtThreshold = computeSlabTax(threshold, sortedSlabs);
                    // Previous tier surcharge on taxAtThreshold (if any)
                    BigDecimal prevSurcharge = BigDecimal.ZERO;
                    for (PayrollTaxRule prev : surchargeSlabs) {
                        BigDecimal pFrom = nonNeg(prev.getThresholdFrom());
                        BigDecimal pTo = prev.getThresholdTo();
                        if (threshold.compareTo(pFrom) > 0 && (pTo == null || threshold.compareTo(pTo) <= 0) && prev.getRatePercent() != null) {
                            prevSurcharge = taxAtThreshold.multiply(prev.getRatePercent()).divide(HUNDRED, 4, roundingMode);
                        }
                    }
                    BigDecimal totalAtThreshold = taxAtThreshold.add(prevSurcharge);
                    BigDecimal maxAllowedTotal = totalAtThreshold.add(taxableIncome.subtract(threshold));
                    BigDecimal actualTotal = taxAfterRebate.add(surcharge);
                    if (actualTotal.compareTo(maxAllowedTotal) > 0) {
                        marginalRelief = actualTotal.subtract(maxAllowedTotal);
                        if (marginalRelief.compareTo(surcharge) > 0) {
                            marginalRelief = surcharge;
                        }
                    }
                }
            }
        }

        BigDecimal taxPlusSurcharge = taxAfterRebate.add(surcharge).subtract(marginalRelief).max(BigDecimal.ZERO);
        BigDecimal cess = taxPlusSurcharge.multiply(nonNeg(cfg.getCessRatePercent())).divide(HUNDRED, 4, roundingMode);
        BigDecimal rawAnnualTax = taxPlusSurcharge.add(cess);
        BigDecimal annualEstimatedTax = rawAnnualTax.setScale(cfg.getRoundingScale(), roundingMode).setScale(4, RoundingMode.HALF_UP);

        BigDecimal tdsAlreadyDeducted = nonNeg(input.tdsAlreadyDeductedInOrg()).add(prevEmployerTds);
        BigDecimal remainingEstimatedTax = annualEstimatedTax.subtract(tdsAlreadyDeducted).max(BigDecimal.ZERO);
        BigDecimal suggestedMonthlyTds = remainingEstimatedTax
                .divide(BigDecimal.valueOf(input.remainingPeriods()), cfg.getRoundingScale(), roundingMode)
                .setScale(4, RoundingMode.HALF_UP)
                .max(BigDecimal.ZERO);

        return new TaxCalculationResult(
                grossSalary.setScale(4, RoundingMode.HALF_UP),
                projectedTaxableSalary.setScale(4, RoundingMode.HALF_UP),
                totalExemptions.setScale(4, RoundingMode.HALF_UP),
                totalDeductions.setScale(4, RoundingMode.HALF_UP),
                taxableIncome.setScale(4, RoundingMode.HALF_UP),
                taxBeforeRebate.setScale(4, RoundingMode.HALF_UP),
                rebate.setScale(4, RoundingMode.HALF_UP),
                surcharge.setScale(4, RoundingMode.HALF_UP),
                marginalRelief.setScale(4, RoundingMode.HALF_UP),
                cess.setScale(4, RoundingMode.HALF_UP),
                annualEstimatedTax,
                tdsAlreadyDeducted.setScale(4, RoundingMode.HALF_UP),
                remainingEstimatedTax,
                input.remainingPeriods(),
                suggestedMonthlyTds
        );
    }

    private BigDecimal computeSlabTax(BigDecimal taxableIncome, List<PayrollTaxSlab> sortedSlabs) {
        BigDecimal totalTax = BigDecimal.ZERO;
        for (PayrollTaxSlab slab : sortedSlabs) {
            BigDecimal low = slab.getLowerBound();
            BigDecimal high = slab.getUpperBound();
            if (taxableIncome.compareTo(low) <= 0) {
                continue;
            }
            BigDecimal upper = (high != null) ? taxableIncome.min(high) : taxableIncome;
            BigDecimal taxableInSlab = upper.subtract(low).max(BigDecimal.ZERO);
            BigDecimal slabTax = taxableInSlab.multiply(slab.getTaxRatePercent()).divide(HUNDRED, 4, RoundingMode.HALF_UP);
            totalTax = totalTax.add(slabTax);
        }
        return totalTax;
    }

    private BigDecimal nonNeg(BigDecimal val) {
        return val != null ? val.max(BigDecimal.ZERO) : BigDecimal.ZERO;
    }
}
