package com.virtualca.service.gst;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Applies statutory Indian GST ITC set-off sequence (Section 49A/49B & Rule 88A):
 * 1. IGST ITC -> IGST, then CGST, then SGST.
 * 2. CGST ITC -> CGST, then IGST (never SGST).
 * 3. SGST ITC -> SGST, then IGST (never CGST).
 * 4. Cess ITC -> Cess only.
 * 5. Reverse-charge (RCM) liability cannot be offset using ITC and must be paid in cash.
 */
@Component
public class GstItcUtilizationCalculator {

    public UtilizationResult calculate(
            BigDecimal outputCgst, BigDecimal outputSgst, BigDecimal outputIgst, BigDecimal outputCess,
            BigDecimal rcmCgst, BigDecimal rcmSgst, BigDecimal rcmIgst, BigDecimal rcmCess,
            BigDecimal availItcCgst, BigDecimal availItcSgst, BigDecimal availItcIgst, BigDecimal availItcCess) {

        BigDecimal remOutCgst = nonNeg(outputCgst);
        BigDecimal remOutSgst = nonNeg(outputSgst);
        BigDecimal remOutIgst = nonNeg(outputIgst);
        BigDecimal remOutCess = nonNeg(outputCess);

        BigDecimal remRcmCgst = nonNeg(rcmCgst);
        BigDecimal remRcmSgst = nonNeg(rcmSgst);
        BigDecimal remRcmIgst = nonNeg(rcmIgst);
        BigDecimal remRcmCess = nonNeg(rcmCess);

        BigDecimal remItcIgst = nonNeg(availItcIgst);
        BigDecimal remItcCgst = nonNeg(availItcCgst);
        BigDecimal remItcSgst = nonNeg(availItcSgst);
        BigDecimal remItcCess = nonNeg(availItcCess);

        // 1. IGST ITC -> IGST -> CGST -> SGST
        BigDecimal igstByIgst = min(remOutIgst, remItcIgst);
        remOutIgst = remOutIgst.subtract(igstByIgst);
        remItcIgst = remItcIgst.subtract(igstByIgst);

        BigDecimal cgstByIgst = min(remOutCgst, remItcIgst);
        remOutCgst = remOutCgst.subtract(cgstByIgst);
        remItcIgst = remItcIgst.subtract(cgstByIgst);

        BigDecimal sgstByIgst = min(remOutSgst, remItcIgst);
        remOutSgst = remOutSgst.subtract(sgstByIgst);
        remItcIgst = remItcIgst.subtract(sgstByIgst);

        // 2. CGST ITC -> CGST -> IGST
        BigDecimal cgstByCgst = min(remOutCgst, remItcCgst);
        remOutCgst = remOutCgst.subtract(cgstByCgst);
        remItcCgst = remItcCgst.subtract(cgstByCgst);

        BigDecimal igstByCgst = min(remOutIgst, remItcCgst);
        remOutIgst = remOutIgst.subtract(igstByCgst);
        remItcCgst = remItcCgst.subtract(igstByCgst);

        // 3. SGST ITC -> SGST -> IGST
        BigDecimal sgstBySgst = min(remOutSgst, remItcSgst);
        remOutSgst = remOutSgst.subtract(sgstBySgst);
        remItcSgst = remItcSgst.subtract(sgstBySgst);

        BigDecimal igstBySgst = min(remOutIgst, remItcSgst);
        remOutIgst = remOutIgst.subtract(igstBySgst);
        remItcSgst = remItcSgst.subtract(igstBySgst);

        // 4. Cess ITC -> Cess
        BigDecimal cessByCess = min(remOutCess, remItcCess);
        remOutCess = remOutCess.subtract(cessByCess);
        remItcCess = remItcCess.subtract(cessByCess);

        BigDecimal totalItcUtilized = scale2(igstByIgst.add(cgstByIgst).add(sgstByIgst)
                .add(cgstByCgst).add(igstByCgst)
                .add(sgstBySgst).add(igstBySgst)
                .add(cessByCess));

        BigDecimal cashOutput = scale2(remOutCgst.add(remOutSgst).add(remOutIgst).add(remOutCess));
        BigDecimal cashRcm = scale2(remRcmCgst.add(remRcmSgst).add(remRcmIgst).add(remRcmCess));
        BigDecimal totalCashPayable = scale2(cashOutput.add(cashRcm));

        return new UtilizationResult(
                scale2(igstByIgst), scale2(cgstByIgst), scale2(sgstByIgst),
                scale2(cgstByCgst), scale2(igstByCgst),
                scale2(sgstBySgst), scale2(igstBySgst),
                scale2(cessByCess),
                totalItcUtilized,
                scale2(remOutCgst), scale2(remOutSgst), scale2(remOutIgst), scale2(remOutCess),
                scale2(remRcmCgst), scale2(remRcmSgst), scale2(remRcmIgst), scale2(remRcmCess),
                totalCashPayable,
                scale2(remItcCgst), scale2(remItcSgst), scale2(remItcIgst), scale2(remItcCess)
        );
    }

    private static BigDecimal nonNeg(BigDecimal v) {
        if (v == null || v.compareTo(BigDecimal.ZERO) <= 0) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return scale2(v);
    }

    private static BigDecimal min(BigDecimal a, BigDecimal b) {
        return a.compareTo(b) <= 0 ? a : b;
    }

    private static BigDecimal scale2(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    public record UtilizationResult(
            BigDecimal igstPaidByIgstItc,
            BigDecimal cgstPaidByIgstItc,
            BigDecimal sgstPaidByIgstItc,
            BigDecimal cgstPaidByCgstItc,
            BigDecimal igstPaidByCgstItc,
            BigDecimal sgstPaidBySgstItc,
            BigDecimal igstPaidBySgstItc,
            BigDecimal cessPaidByCessItc,
            BigDecimal totalItcUtilized,
            BigDecimal cashPayableOutputCgst,
            BigDecimal cashPayableOutputSgst,
            BigDecimal cashPayableOutputIgst,
            BigDecimal cashPayableOutputCess,
            BigDecimal cashPayableRcmCgst,
            BigDecimal cashPayableRcmSgst,
            BigDecimal cashPayableRcmIgst,
            BigDecimal cashPayableRcmCess,
            BigDecimal totalCashPayable,
            BigDecimal remainingItcCgst,
            BigDecimal remainingItcSgst,
            BigDecimal remainingItcIgst,
            BigDecimal remainingItcCess
    ) {}
}
