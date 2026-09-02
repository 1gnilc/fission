package com.gnilc.fission.payment.strategy.provider.shpay;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.stream.Collectors;

/** SHPay ASCII-field MD5 signer. */
@Component
public final class ShPaySigner {
    public String sign(Map<String, String> fields, String secret) {
        if (fields == null) {
            throw new IllegalArgumentException(
                    "SHPay signing fields are missing");
        }
        if (secret == null || secret.isEmpty()) {
            throw new IllegalArgumentException(
                    "SHPay signing Secret is missing");
        }
        String canonical = fields.entrySet().stream()
                .filter(entry -> entry.getValue() != null
                        && !entry.getValue().isEmpty()
                        && !"sign".equals(entry.getKey()))
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("&"));
        return md5(canonical + secret).toUpperCase(java.util.Locale.ROOT);
    }

    public boolean verify(
            Map<String, String> fields,
            String secret,
            String signature) {
        if (signature == null) {
            return false;
        }
        return MessageDigest.isEqual(
                sign(fields, secret).getBytes(StandardCharsets.US_ASCII),
                signature.toUpperCase(java.util.Locale.ROOT)
                        .getBytes(StandardCharsets.US_ASCII));
    }

    private String md5(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("MD5 is unavailable", exception);
        }
    }
}
