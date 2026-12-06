package com.virtualca.service.gst;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GstItcUtilizationCalculatorTest {

    private final GstItcUtilizationCalculator calculator = new GstItcUtilizationCalculator();

    @Test
    void appliesRule88aSequenceProhibitsCgstSgstCrossSetoffAndForcesCashForRcm() {
        // Output: IGST 500, CGST 400, SGST 400, Cess 100
        // RCM: CGST 50, SGST 50
        // ITC: IGST 700, CGST 350, SGST 100, Cess 40
        // Step 1: IGST ITC 700 -> 500 IGST (rem 200) -> 200 CGST (rem 0)
        // Step 2: CGST ITC 350 -> 200 CGST (rem 150, cannot pay SGST!)
        // Step 3: SGST ITC 100 -> 100 SGST (rem 0; remaining SGST output = 300)
        // Step 4: Cess ITC 40 -> 40 Cess (remaining Cess output = 60)
        // Cash = Output SGST 300 + Output Cess 60 + RCM 100 = 460
        GstItcUtilizationCalculator.UtilizationResult res = calculator.calculate(
                new BigDecimal("400"), new BigDecimal("400"), new BigDecimal("500"), new BigDecimal("100"),
                new BigDecimal("50"), new BigDecimal("50"), BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("350"), new BigDecimal("100"), new BigDecimal("700"), new BigDecimal("40"));

        assertEquals(0, new BigDecimal("500.00").compareTo(res.igstPaidByIgstItc()));
        assertEquals(0, new BigDecimal("200.00").compareTo(res.cgstPaidByIgstItc()));
        assertEquals(0, new BigDecimal("200.00").compareTo(res.cgstPaidByCgstItc()));
        assertEquals(0, new BigDecimal("100.00").compareTo(res.sgstPaidBySgstItc()));
        assertEquals(0, new BigDecimal("40.00").compareTo(res.cessPaidByCessItc()));

        assertEquals(0, new BigDecimal("150.00").compareTo(res.remainingItcCgst()));
        assertEquals(0, new BigDecimal("300.00").compareTo(res.cashPayableOutputSgst()));
        assertEquals(0, new BigDecimal("60.00").compareTo(res.cashPayableOutputCess()));
        assertEquals(0, new BigDecimal("50.00").compareTo(res.cashPayableRcmCgst()));
        assertEquals(0, new BigDecimal("460.00").compareTo(res.totalCashPayable()));
    }
}
