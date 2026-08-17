package com.gnilc.novum.payment;

import org.apache.commons.lang3.StringUtils;

import java.util.regex.Pattern;

public final class PaymentErrorSanitizer {
    private static final int MAX_CODE_POINTS = 450;
    private static final Pattern SENSITIVE_VALUE = Pattern.compile(
            "(?i)\\b(account|key|secret|sign(?:ature)?)\\s*[:=]\\s*[^\\s,;]+");
    private static final Pattern LONG_DIGIT_SEQUENCE = Pattern.compile("\\d{6,}");

    private PaymentErrorSanitizer() {
    }

    public static String sanitize(String value, String fallback) {
        if (StringUtils.isBlank(value)) {
            return fallback;
        }
        StringBuilder safe = new StringBuilder();
        value.codePoints()
                .filter(codePoint -> !Character.isISOControl(codePoint))
                .limit(MAX_CODE_POINTS)
                .forEach(safe::appendCodePoint);
        if (safe.isEmpty()) {
            return fallback;
        }
        String redacted = SENSITIVE_VALUE.matcher(safe)
                .replaceAll("$1=[REDACTED]");
        return bounded(LONG_DIGIT_SEQUENCE.matcher(redacted)
                .replaceAll("[REDACTED]"));
    }

    private static String bounded(String value) {
        StringBuilder result = new StringBuilder();
        value.codePoints()
                .limit(MAX_CODE_POINTS)
                .forEach(result::appendCodePoint);
        return result.toString();
    }
}
