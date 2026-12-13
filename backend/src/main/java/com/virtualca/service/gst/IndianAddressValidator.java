package com.virtualca.service.gst;

import java.util.regex.Pattern;

/**
 * Validates optional structured Indian address fields (6-digit PIN code and 2-digit GST state code).
 */
public final class IndianAddressValidator {

    private static final Pattern PINCODE_PATTERN = Pattern.compile("^[1-9][0-9]{5}$");

    private IndianAddressValidator() {}

    public static String normalizeAndValidatePincode(String pincode, String fieldLabel) {
        if (pincode == null || pincode.isBlank()) {
            return null;
        }
        String trimmed = pincode.trim();
        if (!PINCODE_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException(
                    fieldLabel + " must be a valid 6-digit Indian PIN code (cannot start with 0)");
        }
        return trimmed;
    }

    public static String normalizeAndValidateStateCode(String stateCode, String fieldLabel) {
        if (stateCode == null || stateCode.isBlank()) {
            return null;
        }
        String trimmed = stateCode.trim();
        if (!GstinValidator.isValidStateCode(trimmed)) {
            throw new IllegalArgumentException("Invalid Indian state code for " + fieldLabel + ": " + trimmed);
        }
        return trimmed;
    }

    public static void validateStateCodeMatchesGstinIfBothPresent(String stateCode, String gstin, String fieldLabel) {
        if (stateCode == null || stateCode.isBlank() || gstin == null || gstin.isBlank()) {
            return;
        }
        if (GstinValidator.isValid(gstin)) {
            String gstinState = GstinValidator.extractStateCode(gstin);
            if (!stateCode.trim().equals(gstinState)) {
                throw new IllegalArgumentException(
                        fieldLabel + " state code (" + stateCode.trim()
                                + ") does not match GSTIN state code (" + gstinState + ")");
            }
        }
    }

    public static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
