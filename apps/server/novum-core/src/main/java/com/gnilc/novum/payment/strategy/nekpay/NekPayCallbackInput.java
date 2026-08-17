package com.gnilc.novum.payment.strategy.nekpay;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;

import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

final class NekPayCallbackInput {
    private static final int PAYLOAD_LIMIT = 64 * 1024;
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

    private final Map<String, List<String>> values;
    private final String payload;
    private final String contentType;
    private final boolean truncated;
    private final String parseError;

    private NekPayCallbackInput(
            Map<String, List<String>> values,
            String payload,
            String contentType,
            boolean truncated,
            String parseError) {
        this.values = values;
        this.payload = payload;
        this.contentType = contentType;
        this.truncated = truncated;
        this.parseError = parseError;
    }

    static NekPayCallbackInput read(
            HttpServletRequest request,
            ObjectMapper objectMapper) {
        String contentType = truncateContentType(request.getContentType());
        String mediaType = mediaType(contentType);
        try {
            request.setCharacterEncoding(StandardCharsets.UTF_8.name());
            if (isJson(mediaType) || isText(mediaType)) {
                return readBody(request, objectMapper, contentType, mediaType);
            }
            if (!isParameters(mediaType)) {
                return new NekPayCallbackInput(
                        Map.of(), "", contentType, false,
                        "Callback Content-Type is not supported");
            }
            Map<String, List<String>> values = new TreeMap<>();
            request.getParameterMap().forEach((name, rawValues) -> {
                List<String> copied = new ArrayList<>();
                if (rawValues != null) {
                    for (String value : rawValues) {
                        copied.add(value);
                    }
                }
                values.put(name, List.copyOf(copied));
            });
            String stable = stablePayload(values);
            byte[] bytes = stable.getBytes(StandardCharsets.UTF_8);
            boolean truncated = bytes.length > PAYLOAD_LIMIT;
            String payload = truncated ? decodePrefix(bytes) : stable;
            return new NekPayCallbackInput(
                    Map.copyOf(values), payload, contentType, truncated,
                    truncated ? "Callback Payload is too large" : null);
        } catch (RuntimeException exception) {
            throw new NekPayProtocolException("Callback input could not be read", exception);
        } catch (Exception exception) {
            throw new NekPayProtocolException("Callback input could not be read", exception);
        }
    }

    Map<String, String> singleValues() {
        if (parseError != null) {
            throw new NekPayProtocolException(parseError);
        }
        Map<String, String> result = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : values.entrySet()) {
            if (entry.getValue().size() != 1) {
                throw new NekPayProtocolException(
                        "Callback field must have exactly one value");
            }
            result.put(entry.getKey(), entry.getValue().get(0));
        }
        return result;
    }

    String payload() {
        return payload;
    }

    String contentType() {
        return contentType;
    }

    boolean truncated() {
        return truncated;
    }

    private static NekPayCallbackInput readBody(
            HttpServletRequest request,
            ObjectMapper objectMapper,
            String contentType,
            String mediaType) throws IOException {
        byte[] received = request.getInputStream().readNBytes(PAYLOAD_LIMIT + 1);
        boolean truncated = received.length > PAYLOAD_LIMIT;
        byte[] stored = truncated
                ? Arrays.copyOf(received, PAYLOAD_LIMIT)
                : received;
        String raw = decode(stored);
        String payload = redactRaw(raw);
        if (truncated) {
            return new NekPayCallbackInput(
                    Map.of(), payload, contentType, true,
                    "Callback Payload is too large");
        }
        try {
            Map<String, List<String>> values = isJson(mediaType)
                    || raw.stripLeading().startsWith("{")
                    ? jsonValues(raw, objectMapper)
                    : formValues(raw);
            return new NekPayCallbackInput(
                    values, payload, contentType, false, null);
        } catch (RuntimeException | IOException exception) {
            return new NekPayCallbackInput(
                    Map.of(), payload, contentType, false,
                    "Callback Payload is invalid");
        }
    }

    private static Map<String, List<String>> jsonValues(
            String raw,
            ObjectMapper objectMapper) throws IOException {
        Map<String, Object> decoded = objectMapper.readValue(raw, JSON_MAP);
        Map<String, List<String>> values = new TreeMap<>();
        decoded.forEach((name, value) -> {
            if (value == null) {
                values.put(name, List.of(""));
            } else if (value instanceof String
                    || value instanceof Number
                    || value instanceof Boolean) {
                values.put(name, List.of(value.toString()));
            } else {
                throw new NekPayProtocolException(
                        "Callback JSON field is invalid");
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
            values.computeIfAbsent(name, ignored -> new ArrayList<>()).add(value);
        }
        Map<String, List<String>> immutable = new TreeMap<>();
        values.forEach((name, entries) -> immutable.put(name, List.copyOf(entries)));
        return Map.copyOf(immutable);
    }

    private static String stablePayload(Map<String, List<String>> values) {
        List<String> pairs = new ArrayList<>();
        values.forEach((name, fieldValues) -> {
            if (fieldValues.isEmpty()) {
                pairs.add(encode(name) + "=");
                return;
            }
            for (String value : fieldValues) {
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

    private static String decode(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (Exception exception) {
            throw new NekPayProtocolException(
                    "Callback Payload must be UTF-8", exception);
        }
    }

    private static String decodePrefix(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.IGNORE)
                    .onUnmappableCharacter(CodingErrorAction.IGNORE)
                    .decode(ByteBuffer.wrap(bytes, 0, PAYLOAD_LIMIT))
                    .toString();
        } catch (Exception exception) {
            throw new NekPayProtocolException(
                    "Callback payload could not be bounded", exception);
        }
    }

    private static String truncateContentType(String value) {
        if (value == null || value.codePointCount(0, value.length()) <= CONTENT_TYPE_LIMIT) {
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
        return (separator < 0 ? contentType : contentType.substring(0, separator))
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
