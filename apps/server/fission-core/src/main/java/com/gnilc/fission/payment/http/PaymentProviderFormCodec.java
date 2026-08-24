package com.gnilc.fission.payment.http;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Collectors;

public final class PaymentProviderFormCodec {
    private PaymentProviderFormCodec() {
    }

    public static String encode(Map<String, String> fields) {
        return fields.entrySet().stream()
                .map(entry -> encodeValue(entry.getKey()) + "="
                        + encodeValue(entry.getValue()))
                .collect(Collectors.joining("&"));
    }

    private static String encodeValue(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
