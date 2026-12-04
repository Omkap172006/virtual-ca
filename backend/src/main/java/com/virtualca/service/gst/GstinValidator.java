package com.virtualca.service.gst;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Reusable Indian GSTIN validator implementing format, state code, PAN,
 * entity registration character, and official Mod-36 checksum verification.
 */
public final class GstinValidator {

    private static final String CHECKSUM_CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final Pattern GSTIN_PATTERN =
            Pattern.compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$");
    private static final Pattern PAN_PATTERN =
            Pattern.compile("^[A-Z]{5}[0-9]{4}[A-Z]{1}$");

    private static final Set<String> VALID_STATE_CODES = Set.of(
            "01", "02", "03", "04", "05", "06", "07", "08", "09", "10",
            "11", "12", "13", "14", "15", "16", "17", "18", "19", "20",
            "21", "22", "23", "24", "25", "26", "27", "28", "29", "30",
            "31", "32", "33", "34", "35", "36", "37", "38", "97", "99"
    );

    private GstinValidator() {}

    public static String validateAndNormalize(String gstin) {
        if (gstin == null || gstin.isBlank()) {
            throw new IllegalArgumentException("GSTIN is required");
        }
        String normalized = gstin.trim().toUpperCase(Locale.ROOT);
        if (normalized.length() != 15) {
            throw new IllegalArgumentException("GSTIN must be exactly 15 characters");
        }
        if (!GSTIN_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid GSTIN format. Expected 15-character Indian GSTIN.");
        }

        String stateCode = normalized.substring(0, 2);
        if (!VALID_STATE_CODES.contains(stateCode)) {
            throw new IllegalArgumentException("Invalid GSTIN state code: " + stateCode);
        }

        String pan = normalized.substring(2, 12);
        if (!PAN_PATTERN.matcher(pan).matches()) {
            throw new IllegalArgumentException("Invalid PAN component in GSTIN");
        }

        char expectedCheckDigit = computeCheckDigit(normalized.substring(0, 14));
        char actualCheckDigit = normalized.charAt(14);
        if (actualCheckDigit != expectedCheckDigit) {
            throw new IllegalArgumentException(
                    "Invalid GSTIN checksum digit. Expected '" + expectedCheckDigit + "' but found '" + actualCheckDigit + "'.");
        }

        return normalized;
    }

    public static boolean isValid(String gstin) {
        try {
            validateAndNormalize(gstin);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public static String extractStateCode(String gstin) {
        return validateAndNormalize(gstin).substring(0, 2);
    }

    public static String extractPan(String gstin) {
        return validateAndNormalize(gstin).substring(2, 12);
    }

    public static boolean isValidStateCode(String stateCode) {
        return stateCode != null && VALID_STATE_CODES.contains(stateCode.trim());
    }

    public static char computeCheckDigit(String first14) {
        if (first14 == null || first14.length() != 14) {
            throw new IllegalArgumentException("First 14 characters of GSTIN are required to compute checksum");
        }
        String upper = first14.toUpperCase(Locale.ROOT);
        int sum = 0;
        for (int i = 0; i < 14; i++) {
            int codePoint = CHECKSUM_CHARS.indexOf(upper.charAt(i));
            if (codePoint < 0) {
                throw new IllegalArgumentException("Invalid character in GSTIN at index " + i);
            }
            int factor = (i % 2 == 0) ? 1 : 2;
            int product = codePoint * factor;
            sum += (product / 36) + (product % 36);
        }
        int checkCodePoint = (36 - (sum % 36)) % 36;
        return CHECKSUM_CHARS.charAt(checkCodePoint);
    }
}
