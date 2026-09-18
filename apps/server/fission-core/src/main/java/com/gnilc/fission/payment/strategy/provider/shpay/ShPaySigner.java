package com.gnilc.fission.payment.strategy.provider.shpay;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.stream.Collectors;

/** 按 SHPay 字段排序规则生成 MD5 签名，不复用 MCH-MD5 的密钥拼接格式。 */
@Component
public final class ShPaySigner {
    /** 忽略 sign 与空值字段，按字段名排序后直接追加密钥；密钥和原始字段值不得修剪或规范化。 */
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

    /** 按协议接受十六进制签名的大小写差异，并以恒定时间比较生成的签名。 */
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
