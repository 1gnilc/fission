package com.gnilc.fission.payment.strategy.provider.xingqiupay;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Component
public final class XingQiuPaySigner {
    public String signRequest(String appId, String secret, String timestamp, String nonce, String body) {
        return HexFormat.of().formatHex(digest((appId + secret + timestamp + nonce + body)
                .getBytes(StandardCharsets.UTF_8)));
    }

    public boolean verifyCallback(byte[] body, String secret, String timestamp, String signature) {
        if (signature == null || !signature.matches("[0-9a-f]{64}")) {
            return false;
        }
        MessageDigest digest = sha256();
        digest.update(body);
        digest.update(secret.getBytes(StandardCharsets.UTF_8));
        digest.update(timestamp.getBytes(StandardCharsets.UTF_8));
        return MessageDigest.isEqual(digest.digest(), HexFormat.of().parseHex(signature));
    }

    private byte[] digest(byte[] value) {
        return sha256().digest(value);
    }

    private MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
