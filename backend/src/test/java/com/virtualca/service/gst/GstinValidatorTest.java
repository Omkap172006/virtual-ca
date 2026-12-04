package com.virtualca.service.gst;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GstinValidatorTest {

    private static String makeValidGstin(String first14) {
        return first14 + GstinValidator.computeCheckDigit(first14);
    }

    @Test
    void validateAndNormalize_validGstins_succeedAndNormalize() {
        String g1 = makeValidGstin("27AAACP1234A1Z");
        String g2 = makeValidGstin("29ABCDE1234F2Z");
        String g3 = makeValidGstin("07AABCU9603R1Z");

        assertEquals(g1, GstinValidator.validateAndNormalize(" " + g1.toLowerCase() + " "));
        assertTrue(GstinValidator.isValid(g2));
        assertEquals("29", GstinValidator.extractStateCode(g2));
        assertEquals("ABCDE1234F", GstinValidator.extractPan(g2));
        assertTrue(GstinValidator.isValid(g3));
        assertTrue(GstinValidator.isValidStateCode("27"));
        assertTrue(GstinValidator.isValidStateCode("97"));
    }

    @Test
    void validateAndNormalize_invalidFormatAndComponents_rejected() {
        assertThrows(IllegalArgumentException.class, () -> GstinValidator.validateAndNormalize(null));
        assertThrows(IllegalArgumentException.class, () -> GstinValidator.validateAndNormalize("   "));
        assertThrows(IllegalArgumentException.class, () -> GstinValidator.validateAndNormalize("27AAACP1234A1Z")); // 14 chars
        assertThrows(IllegalArgumentException.class, () -> GstinValidator.validateAndNormalize("00AAACP1234A1Z5")); // invalid state 00
        assertThrows(IllegalArgumentException.class, () -> GstinValidator.validateAndNormalize("98AAACP1234A1Z5")); // invalid state 98
        assertThrows(IllegalArgumentException.class, () -> GstinValidator.validateAndNormalize("27123451234A1Z5")); // invalid PAN
        assertThrows(IllegalArgumentException.class, () -> GstinValidator.validateAndNormalize("27AAACP1234A0Z5")); // entity char 0 invalid
        assertThrows(IllegalArgumentException.class, () -> GstinValidator.validateAndNormalize("27AAACP1234A1X5")); // 14th char must be Z
    }

    @Test
    void validateAndNormalize_wrongChecksum_rejected() {
        String valid = makeValidGstin("27AAACP1234A1Z");
        char goodCheck = valid.charAt(14);
        char badCheck = (goodCheck == 'A') ? 'B' : 'A';
        String tampered = valid.substring(0, 14) + badCheck;

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> GstinValidator.validateAndNormalize(tampered));
        assertTrue(ex.getMessage().contains("checksum"));
        assertFalse(GstinValidator.isValid(tampered));
    }
}
