package com.gnilc.fission.payment;

import org.apache.commons.lang3.StringUtils;

import java.util.regex.Pattern;

/** 将支付异常诊断限制为可安全写入应用日志和错误字段的短文本。 */
public final class PaymentErrorSanitizer {
    private static final int MAX_CODE_POINTS = 450;
    private static final Pattern SENSITIVE_VALUE = Pattern.compile(
            "(?i)\\b(account|key|secret|sign(?:ature)?|mch(?:[_-]|\\s)?id|"
                    + "merchant(?:[_-]|\\s)?id)\\b[\\\"']?\\s*[:=]\\s*"
                    + "[\\\"']?[^\\s,;\\\"'}]+[\\\"']?");
    private static final Pattern LONG_DIGIT_SEQUENCE = Pattern.compile("\\d{6,}");

    private PaymentErrorSanitizer() {
    }

    /**
     * 删除控制字符，隐藏账号、Secret、签名、Mch ID 和长数字，并限制为 450 个码点。
     */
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
