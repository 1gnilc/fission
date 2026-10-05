package com.gnilc.fission.payment.strategy.provider.allpay;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.stream.Collectors;

/** Allpay signs nonblank scalar fields in key order, followed by &key=secret. */
@Component
public final class AllpaySigner {
    public String sign(Map<String, ?> fields, String secret) {
        if (fields == null || secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("Allpay signing inputs are missing");
        }
        String source = fields.entrySet().stream()
                .filter(entry -> !"sign".equals(entry.getKey())
                        && entry.getValue() != null
                        && !(entry.getValue() instanceof java.util.Collection<?>)
                        && !entry.getValue().getClass().isArray()
                        && !entry.getValue().toString().codePoints().allMatch(
                                point -> Character.isWhitespace(point) || Character.isSpaceChar(point)))
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("&")) + "&key=" + secret;
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("MD5")
                    .digest(source.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("MD5 is unavailable", exception);
        }
    }

    public boolean verify(Map<String, ?> fields, String secret, String signature) {
        return signature != null && MessageDigest.isEqual(
                sign(fields, secret).getBytes(StandardCharsets.US_ASCII),
                signature.getBytes(StandardCharsets.US_ASCII));
    }
}
