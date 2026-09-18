package com.gnilc.fission.payment.strategy.callback;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.PaymentErrorSanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Value;

import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

import static com.gnilc.fission.payment.PaymentTransactionDataRules.MAX_BYTES;

/** 单次回调请求的只读快照，分别保留验签所需字段和可落库的脱敏报文。 */
@Value
public final class ProviderCallbackRequestSnapshot {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProviderCallbackRequestSnapshot.class);
    private static final int CONTENT_TYPE_LIMIT = 191;
    private static final TypeReference<LinkedHashMap<String, Object>> JSON_MAP =
            new TypeReference<>() {
            };
    private static final Pattern JSON_SENSITIVE_VALUE = Pattern.compile(
            "(?i)(\"(?:sign|signature|secret|key|receive_account|receiveAccount"
                    + "|account_number|accountNumber)\"\\s*:\\s*\")"
                    + "(?:\\\\.|[^\"\\\\])*(\")");
    private static final Pattern TEXT_SENSITIVE_VALUE = Pattern.compile(
            "(?i)(^|[&\\s])((?:sign|signature|secret|key|receive_account"
                    + "|receiveAccount|account_number|accountNumber)=)[^&\\s]*");

    /** 原始字段名到全部值的映射，保留重复值供协议校验，不可作为脱敏日志直接输出。 */
    Map<String, List<String>> fieldValues;
    /** 按大小上限保留并脱敏的报文文本，用于审计而非验签。 */
    String sanitizedPayload;
    /** 按一百九十一个字符上限保留的请求 Content-Type，缺失时可为 {@code null}。 */
    String contentType;
    /** 报文是否超过大小上限而被截断；截断请求不能进入正常验签应用。 */
    boolean truncated;
    /** 捕获或解析阶段的稳定错误码；未发现该类错误时为 {@code null}，仍需后续协议验签。 */
    String validationErrorCode;

    /** 有界读取并解析 JSON、表单或文本请求，不采集来源 IP。 */
    static ProviderCallbackRequestSnapshot capture(
            HttpServletRequest servletRequest,
            ObjectMapper objectMapper,
            String transactionNo) throws IOException {
        String contentType = truncateContentType(servletRequest.getContentType());
        String mediaType = mediaType(contentType);
        servletRequest.setCharacterEncoding(StandardCharsets.UTF_8.name());
        if (isJson(mediaType) || isText(mediaType)) {
            return captureBody(
                    servletRequest, objectMapper, contentType, mediaType, transactionNo);
        }
        if (!isParameters(mediaType)) {
            return invalid(
                    Map.of(), "", contentType, false,
                    "CALLBACK_CONTENT_TYPE_UNSUPPORTED");
        }
        Map<String, List<String>> values = new TreeMap<>();
        servletRequest.getParameterMap().forEach((name, rawValues) -> {
            List<String> copied = new ArrayList<>();
            if (rawValues != null) {
                Collections.addAll(copied, rawValues);
            }
            values.put(name, List.copyOf(copied));
        });
        String stablePayload = stablePayload(values);
        byte[] bytes = stablePayload.getBytes(StandardCharsets.UTF_8);
        boolean truncated = bytes.length > MAX_BYTES;
        String payload = truncated
                ? decodePrefix(bytes)
                : stablePayload;
        return new ProviderCallbackRequestSnapshot(
                Map.copyOf(values),
                payload,
                contentType,
                truncated,
                truncated ? "CALLBACK_PAYLOAD_TOO_LARGE" : null);
    }

    /**
     * 返回验签使用的单值字段；重复字段、超限或非法报文在此统一拒绝。
     */
    public Map<String, String> requireSingleValueFields()
            throws InvalidPaymentCallbackException {
        if (validationErrorCode != null) {
            throw new InvalidPaymentCallbackException(
                    validationErrorCode, null);
        }
        Map<String, String> result = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : fieldValues.entrySet()) {
            if (entry.getValue().size() != 1) {
                throw new InvalidPaymentCallbackException(
                        "CALLBACK_FIELD_VALUE_COUNT_INVALID field="
                                + PaymentErrorSanitizer.transactionNo(entry.getKey())
                                + " count=" + entry.getValue().size(), null);
            }
            result.put(entry.getKey(), entry.getValue().get(0));
        }
        return result;
    }

    /**
     * Returns single-valued Form fields and rejects JSON or text transports.
     */
    public Map<String, String> requireFormSingleValueFields()
            throws InvalidPaymentCallbackException {
        if (!isParameters(mediaType(contentType))) {
            throw new InvalidPaymentCallbackException(
                    "CALLBACK_CONTENT_TYPE_UNSUPPORTED", null);
        }
        return requireSingleValueFields();
    }

    private static ProviderCallbackRequestSnapshot captureBody(
            HttpServletRequest servletRequest,
            ObjectMapper objectMapper,
            String contentType,
            String mediaType,
            String transactionNo) throws IOException {
        byte[] received = servletRequest.getInputStream().readNBytes(MAX_BYTES + 1);
        boolean truncated = received.length > MAX_BYTES;
        byte[] stored = truncated
                ? Arrays.copyOf(received, MAX_BYTES)
                : received;
        String raw;
        try {
            raw = decode(stored);
        } catch (CharacterCodingException exception) {
            LOGGER.warn("event=payment.callback.capture.invalid transactionNo={} phase=REQUEST_DECODE "
                    + "receivedBytes={} truncated={} reason={} stack={}",
                    PaymentErrorSanitizer.transactionNo(transactionNo), received.length, truncated,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            return invalid(
                    Map.of(), "", contentType, truncated,
                    "CALLBACK_PAYLOAD_NOT_UTF8");
        }
        String sanitizedPayload = redactRaw(raw);
        if (truncated) {
            return invalid(
                    Map.of(), sanitizedPayload, contentType, true,
                    "CALLBACK_PAYLOAD_TOO_LARGE");
        }
        try {
            Map<String, List<String>> values = isJson(mediaType)
                    || raw.stripLeading().startsWith("{")
                    ? jsonValues(raw, objectMapper)
                    : formValues(raw);
            return new ProviderCallbackRequestSnapshot(
                    values, sanitizedPayload, contentType, false, null);
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("event=payment.callback.capture.invalid transactionNo={} phase=REQUEST_PARSE "
                    + "receivedBytes={} reason={} stack={}",
                    PaymentErrorSanitizer.transactionNo(transactionNo), received.length,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            return invalid(
                    Map.of(), sanitizedPayload, contentType, false,
                    "CALLBACK_PAYLOAD_INVALID");
        }
    }

    private static ProviderCallbackRequestSnapshot invalid(
            Map<String, List<String>> values,
            String payload,
            String contentType,
            boolean truncated,
            String validationErrorCode) {
        return new ProviderCallbackRequestSnapshot(
                values, payload, contentType, truncated, validationErrorCode);
    }

    private static Map<String, List<String>> jsonValues(
            String raw,
            ObjectMapper objectMapper) throws IOException {
        // 禁止重复 JSON Key，避免签名方和业务方对同一字段取值不一致。
        Map<String, Object> decoded = objectMapper.readerFor(JSON_MAP)
                .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .readValue(raw);
        if (decoded == null) {
            throw new IllegalArgumentException("Callback JSON is empty");
        }
        Map<String, List<String>> values = new TreeMap<>();
        decoded.forEach((name, value) -> {
            if (value == null) {
                values.put(name, List.of(""));
            } else if (value instanceof String
                    || value instanceof Number
                    || value instanceof Boolean) {
                values.put(name, List.of(value.toString()));
            } else {
                throw new IllegalArgumentException(
                        "Callback JSON field is invalid: field=" + PaymentErrorSanitizer.transactionNo(name));
            }
        });
        return Map.copyOf(values);
    }

    private static Map<String, List<String>> formValues(String raw) {
        Map<String, List<String>> values = new TreeMap<>();
        if (raw.isEmpty()) {
            return Map.of();
        }
        for (String pair : raw.split("&", -1)) {
            int separator = pair.indexOf('=');
            String name = decodeForm(separator < 0
                    ? pair : pair.substring(0, separator));
            String value = decodeForm(separator < 0
                    ? "" : pair.substring(separator + 1));
            values.computeIfAbsent(name, ignored -> new ArrayList<>())
                    .add(value);
        }
        Map<String, List<String>> immutable = new TreeMap<>();
        values.forEach((name, entries) ->
                immutable.put(name, List.copyOf(entries)));
        return Map.copyOf(immutable);
    }

    private static String stablePayload(Map<String, List<String>> values) {
        List<String> pairs = new ArrayList<>();
        values.forEach((name, entries) -> {
            if (entries.isEmpty()) {
                pairs.add(encode(name) + "=");
                return;
            }
            for (String value : entries) {
                String visible = isSensitive(name) ? "[REDACTED]" : value;
                pairs.add(encode(name) + "=" + encode(visible));
            }
        });
        return String.join("&", pairs);
    }

    private static boolean isSensitive(String name) {
        return "sign".equalsIgnoreCase(name)
                || "signature".equalsIgnoreCase(name)
                || "secret".equalsIgnoreCase(name)
                || "key".equalsIgnoreCase(name)
                || "receive_account".equalsIgnoreCase(name)
                || "receiveAccount".equalsIgnoreCase(name)
                || "account_number".equalsIgnoreCase(name)
                || "accountNumber".equalsIgnoreCase(name);
    }

    private static String encode(String value) {
        return URLEncoder.encode(
                value == null ? "" : value, StandardCharsets.UTF_8);
    }

    private static String decodeForm(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static String decode(byte[] bytes)
            throws CharacterCodingException {
        return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString();
    }

    private static String decodePrefix(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.IGNORE)
                    .onUnmappableCharacter(CodingErrorAction.IGNORE)
                    .decode(ByteBuffer.wrap(bytes, 0, MAX_BYTES))
                    .toString();
        } catch (CharacterCodingException exception) {
            throw new IllegalStateException(
                    "Callback payload could not be bounded", exception);
        }
    }

    private static String truncateContentType(String value) {
        if (value == null
                || value.codePointCount(0, value.length())
                <= CONTENT_TYPE_LIMIT) {
            return value;
        }
        int end = value.offsetByCodePoints(0, CONTENT_TYPE_LIMIT);
        return value.substring(0, end);
    }

    private static String mediaType(String contentType) {
        if (contentType == null) {
            return null;
        }
        int separator = contentType.indexOf(';');
        return (separator < 0
                ? contentType
                : contentType.substring(0, separator))
                .strip()
                .toLowerCase(Locale.ROOT);
    }

    private static boolean isJson(String mediaType) {
        return "application/json".equals(mediaType)
                || mediaType != null && mediaType.endsWith("+json");
    }

    private static boolean isText(String mediaType) {
        return mediaType != null && mediaType.startsWith("text/");
    }

    private static boolean isParameters(String mediaType) {
        return mediaType == null
                || "application/x-www-form-urlencoded".equals(mediaType);
    }

    private static String redactRaw(String value) {
        String jsonRedacted = JSON_SENSITIVE_VALUE.matcher(value)
                .replaceAll("$1[REDACTED]$2");
        return TEXT_SENSITIVE_VALUE.matcher(jsonRedacted)
                .replaceAll("$1$2[REDACTED]");
    }
}
