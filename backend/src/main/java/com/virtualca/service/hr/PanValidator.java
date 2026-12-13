package com.virtualca.service.hr;

import java.util.Locale;
import java.util.regex.Pattern;

public final class PanValidator {

    private static final Pattern PAN_PATTERN = Pattern.compile("^[A-Z]{5}[0-9]{4}[A-Z]$");

    private PanValidator() {}

    public static String validateAndNormalize(String rawPan) {
        if (rawPan == null || rawPan.isBlank()) {
            throw new IllegalArgumentException("PAN must not be blank");
        }
        String normalized = rawPan.trim().toUpperCase(Locale.ROOT);
        if (!PAN_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid Indian PAN format. Expected 10 characters (e.g., ABCDE1234F)");
        }
        return normalized;
    }

    public static String mask(String normalizedPan) {
        if (normalizedPan == null || normalizedPan.length() != 10) {
            return "**********";
        }
        return "XXXXXX" + normalizedPan.substring(6);
    }
}
