package com.virtualca.service.gst;

import com.virtualca.dto.gst.GstCalculationResponse;
import com.virtualca.dto.gst.GstDocumentLineRequest;
import com.virtualca.dto.gst.GstDocumentLineResponse;
import com.virtualca.model.gst.GstSupplyCategory;
import com.virtualca.model.gst.GstSupplyType;
import com.virtualca.model.gst.GstTaxRate;
import com.virtualca.repository.gst.GstTaxRateRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class GstCalculationService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TWO = new BigDecimal("2");

    private final GstTaxRateRepository taxRateRepository;

    public GstCalculationService(GstTaxRateRepository taxRateRepository) {
        this.taxRateRepository = taxRateRepository;
    }

    public GstCalculationResponse calculate(UUID organizationId,
                                            LocalDate documentDate,
                                            String supplierStateCode,
                                            String placeOfSupplyStateCode,
                                            List<GstDocumentLineRequest> lineRequests) {
        if (!GstinValidator.isValidStateCode(supplierStateCode)) {
            throw new IllegalArgumentException("Invalid supplier state code: " + supplierStateCode);
        }
        if (!GstinValidator.isValidStateCode(placeOfSupplyStateCode)) {
            throw new IllegalArgumentException("Invalid place of supply state code: " + placeOfSupplyStateCode);
        }
        if (lineRequests == null || lineRequests.isEmpty()) {
            throw new IllegalArgumentException("At least one line item is required for GST calculation");
        }

        String normalizedSupplierState = supplierStateCode.trim();
        String normalizedPosState = placeOfSupplyStateCode.trim();
        GstSupplyType supplyType = normalizedSupplierState.equals(normalizedPosState)
                ? GstSupplyType.INTRA_STATE
                : GstSupplyType.INTER_STATE;

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal discountTotal = BigDecimal.ZERO;
        BigDecimal taxableTotal = BigDecimal.ZERO;
        BigDecimal cgstTotal = BigDecimal.ZERO;
        BigDecimal sgstTotal = BigDecimal.ZERO;
        BigDecimal igstTotal = BigDecimal.ZERO;
        BigDecimal cessTotal = BigDecimal.ZERO;

        List<GstDocumentLineResponse> computedLines = new ArrayList<>();
        int lineNum = 1;

        for (GstDocumentLineRequest req : lineRequests) {
            BigDecimal qty = safe(req.getQuantity());
            BigDecimal price = safe(req.getUnitPrice());
            BigDecimal discount = safe(req.getDiscountAmount());

            if (qty.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Quantity must be greater than zero on line " + lineNum);
            }
            if (price.compareTo(BigDecimal.ZERO) < 0 || discount.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Unit price and discount cannot be negative on line " + lineNum);
            }

            BigDecimal lineGross = scale2(qty.multiply(price));
            if (discount.compareTo(lineGross) > 0) {
                throw new IllegalArgumentException("Discount cannot exceed line amount on line " + lineNum);
            }
            BigDecimal taxableValue = scale2(lineGross.subtract(discount));

            ResolvedRate resolved = resolveRate(organizationId, documentDate, req);
            GstSupplyCategory supplyCategory = req.getSupplyCategory() != null
                    ? req.getSupplyCategory()
                    : GstSupplyCategory.TAXABLE;
            if ((supplyCategory == GstSupplyCategory.NIL_RATED
                    || supplyCategory == GstSupplyCategory.EXEMPT
                    || supplyCategory == GstSupplyCategory.NON_GST)
                    && (resolved.ratePercent.compareTo(BigDecimal.ZERO) > 0
                    || resolved.cessPercent.compareTo(BigDecimal.ZERO) > 0)) {
                throw new IllegalArgumentException(
                        "Tax rate and cess must be 0% for " + supplyCategory + " supplies on line " + lineNum);
            }
            BigDecimal totalGst = scale2(taxableValue.multiply(resolved.ratePercent).divide(HUNDRED, 4, RoundingMode.HALF_UP));
            BigDecimal cgst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal sgst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal igst = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            if (supplyType == GstSupplyType.INTRA_STATE) {
                cgst = scale2(totalGst.divide(TWO, 4, RoundingMode.HALF_UP));
                sgst = scale2(totalGst.subtract(cgst));
            } else {
                igst = totalGst;
            }

            BigDecimal cess = scale2(taxableValue.multiply(resolved.cessPercent).divide(HUNDRED, 4, RoundingMode.HALF_UP));
            BigDecimal lineTotal = scale2(taxableValue.add(cgst).add(sgst).add(igst).add(cess));

            GstDocumentLineResponse lineResp = new GstDocumentLineResponse();
            lineResp.setLineNumber(lineNum++);
            lineResp.setDescription(req.getDescription().trim());
            lineResp.setHsnSacCode(req.getHsnSacCode() != null ? req.getHsnSacCode().trim().toUpperCase() : null);
            lineResp.setQuantity(qty);
            lineResp.setUnitPrice(price);
            lineResp.setDiscountAmount(discount);
            lineResp.setTaxRateId(resolved.taxRateId);
            lineResp.setTaxRateName(resolved.taxRateName);
            lineResp.setTaxRatePercent(resolved.ratePercent);
            lineResp.setCessPercent(resolved.cessPercent);
            lineResp.setTaxableValue(taxableValue);
            lineResp.setCgstAmount(cgst);
            lineResp.setSgstAmount(sgst);
            lineResp.setIgstAmount(igst);
            lineResp.setCessAmount(cess);
            lineResp.setLineTotal(lineTotal);
            lineResp.setAccountId(req.getAccountId());
            lineResp.setItcEligible(req.getItcEligible() == null || req.getItcEligible());
            lineResp.setSupplyCategory(supplyCategory);

            computedLines.add(lineResp);

            subtotal = subtotal.add(lineGross);
            discountTotal = discountTotal.add(discount);
            taxableTotal = taxableTotal.add(taxableValue);
            cgstTotal = cgstTotal.add(cgst);
            sgstTotal = sgstTotal.add(sgst);
            igstTotal = igstTotal.add(igst);
            cessTotal = cessTotal.add(cess);
        }

        BigDecimal grandTotal = scale2(taxableTotal.add(cgstTotal).add(sgstTotal).add(igstTotal).add(cessTotal));

        GstCalculationResponse resp = new GstCalculationResponse();
        resp.setSupplierStateCode(normalizedSupplierState);
        resp.setPlaceOfSupplyStateCode(normalizedPosState);
        resp.setSupplyType(supplyType);
        resp.setSubtotalAmount(scale2(subtotal));
        resp.setDiscountTotal(scale2(discountTotal));
        resp.setTaxableTotal(scale2(taxableTotal));
        resp.setCgstTotal(scale2(cgstTotal));
        resp.setSgstTotal(scale2(sgstTotal));
        resp.setIgstTotal(scale2(igstTotal));
        resp.setCessTotal(scale2(cessTotal));
        resp.setRoundOffAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        resp.setGrandTotal(grandTotal);
        resp.setLines(computedLines);
        return resp;
    }

    private ResolvedRate resolveRate(UUID organizationId, LocalDate documentDate, GstDocumentLineRequest req) {
        if (req.getTaxRateId() != null) {
            GstTaxRate rate = taxRateRepository.findByIdAndOrganizationId(req.getTaxRateId(), organizationId)
                    .orElseThrow(() -> new IllegalArgumentException("Tax rate does not belong to this organization"));
            if (!rate.isActive()) {
                throw new IllegalArgumentException("Tax rate '" + rate.getName() + "' is inactive");
            }
            if (documentDate != null) {
                if (documentDate.isBefore(rate.getEffectiveFrom())
                        || (rate.getEffectiveTo() != null && documentDate.isAfter(rate.getEffectiveTo()))) {
                    throw new IllegalArgumentException(
                            "Tax rate '" + rate.getName() + "' is not effective on " + documentDate);
                }
            }
            return new ResolvedRate(rate.getId(), rate.getName(), safe(rate.getRatePercent()), safe(rate.getCessPercent()));
        }
        BigDecimal ratePct = safe(req.getTaxRatePercent());
        BigDecimal cessPct = safe(req.getCessPercent());
        return new ResolvedRate(null, ratePct.stripTrailingZeros().toPlainString() + "%", ratePct, cessPct);
    }

    private static BigDecimal safe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private static BigDecimal scale2(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private record ResolvedRate(UUID taxRateId, String taxRateName, BigDecimal ratePercent, BigDecimal cessPercent) {}
}
