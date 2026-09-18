package com.gnilc.fission.payment;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.apache.commons.lang3.StringUtils;

import java.net.URI;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.regex.Pattern;

/** 将支付异常诊断限制为可安全写入应用日志和错误字段的短文本。 */
public final class PaymentErrorSanitizer {
    private static final int MAX_CODE_POINTS = 450;
    private static final Pattern SENSITIVE_VALUE = Pattern.compile(
            "(?i)\\b(account(?:[_-]?(?:no|number|name|holder))?|"
                    + "(?:api[_-]?|collection[_-]?)?(?:key|secret)|sign(?:ature)?|"
                    + "mch(?:[_-]|\\s)?id|mchtId|merchant(?:[_-]|\\s)?id|"
                    + "payeeName|email|phone|mobile)\\b[\\\"']?\\s*[:=]\\s*"
                    + "(?:\"[^\"]*\"|'[^']*'|[^\\s,;\\\"'}]+)");
    private static final Pattern URL = Pattern.compile("https?://[^\\s\\\"'<>]+", Pattern.CASE_INSENSITIVE);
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
        String redacted = SENSITIVE_VALUE.matcher(value).replaceAll("$1=[REDACTED]");
        redacted = URL.matcher(redacted).replaceAll(match -> {
            try {
                return java.util.regex.Matcher.quoteReplacement(endpoint(URI.create(match.group())));
            } catch (IllegalArgumentException exception) {
                return "[REDACTED_URL]";
            }
        });
        StringBuilder safe = new StringBuilder();
        redacted.codePoints()
                .filter(codePoint -> !Character.isISOControl(codePoint))
                .limit(MAX_CODE_POINTS)
                .forEach(safe::appendCodePoint);
        if (safe.isEmpty()) {
            return fallback;
        }
        return bounded(LONG_DIGIT_SEQUENCE.matcher(safe)
                .replaceAll("[REDACTED]"));
    }

    /** 交易引用是日志关联字段，单独校验允许字符，不能按自由诊断文本脱敏后丢失身份。 */
    public static String transactionNo(String value) {
        if (value == null) {
            return "missing";
        }
        return value.matches("[A-Za-z0-9_-]{1,191}") ? value : "invalid";
    }

    /** 只保留 Provider 地址的协议、主机、端口和路径，去除凭据、查询参数及片段。 */
    public static String endpoint(URI value) {
        if (value == null || value.getHost() == null) {
            return "missing";
        }
        return value.getScheme() + "://" + value.getHost()
                + (value.getPort() < 0 ? "" : ":" + value.getPort())
                + (value.getRawPath() == null ? "" : value.getRawPath());
    }

    public static String reason(Throwable exception) {
        if (exception instanceof JsonProcessingException json) {
            // Jackson 错误文案可能回显含凭据的原始响应，因此只保留异常类型和解析位置。
            var location = json.getLocation();
            return exception.getClass().getSimpleName()
                    + (location == null ? "" : " at line " + location.getLineNr()
                    + " column " + location.getColumnNr());
        }
        return sanitize(exception.getMessage(), exception.getClass().getSimpleName());
    }

    /** 保留栈帧及 cause/suppressed 链，每层异常消息先脱敏，不直接输出原始诊断。 */
    public static String stackTrace(Throwable exception) {
        StringBuilder result = new StringBuilder();
        appendStackTrace(result, exception, "", Collections.newSetFromMap(new IdentityHashMap<>()));
        return result.toString();
    }

    private static void appendStackTrace(
            StringBuilder result, Throwable exception, String prefix, Set<Throwable> seen) {
        if (!seen.add(exception)) {
            result.append('\n').append(prefix).append("[CIRCULAR REFERENCE: ")
                    .append(exception.getClass().getName()).append(']');
            return;
        }
        result.append('\n').append(prefix).append(exception.getClass().getName())
                .append(": ").append(reason(exception));
        for (StackTraceElement frame : exception.getStackTrace()) {
            result.append("\n\tat ").append(frame);
        }
        for (Throwable suppressed : exception.getSuppressed()) {
            appendStackTrace(result, suppressed, "Suppressed: ", seen);
        }
        if (exception.getCause() != null) {
            appendStackTrace(result, exception.getCause(), "Caused by: ", seen);
        }
    }

    private static String bounded(String value) {
        StringBuilder result = new StringBuilder();
        value.codePoints()
                .limit(MAX_CODE_POINTS)
                .forEach(result::appendCodePoint);
        return result.toString();
    }
}
