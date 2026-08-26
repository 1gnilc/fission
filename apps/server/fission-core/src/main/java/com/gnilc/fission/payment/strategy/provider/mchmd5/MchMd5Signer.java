package com.gnilc.fission.payment.strategy.provider.mchmd5;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Map;
import java.util.stream.Collectors;

/** 按 Provider 约定生成和校验 MCH-MD5 签名。 */
@Component
public final class MchMd5Signer {
    /** 对参与签名的非空字段按字段名排序后追加 Secret。 */
    public String sign(Map<String, String> fields, String secret) {
        String canonical = fields.entrySet().stream()
                .filter(entry -> participates(entry.getKey(), entry.getValue()))
                .sorted(Map.Entry.comparingByKey(Comparator.naturalOrder()))
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("&"));
        String source = canonical.isEmpty()
                ? "key=" + secret
                : canonical + "&key=" + secret;
        return md5(source);
    }

    public boolean verify(
            Map<String, String> fields,
            String secret,
            String signature) {
        if (signature == null) {
            return false;
        }
        byte[] expected = sign(fields, secret)
                .getBytes(StandardCharsets.US_ASCII);
        byte[] actual = signature.toLowerCase()
                .getBytes(StandardCharsets.US_ASCII);
        // 使用恒定时间比较，避免普通字符串比较泄露匹配前缀。
        return MessageDigest.isEqual(expected, actual);
    }

    private boolean participates(String name, String value) {
        return value != null
                && !value.isEmpty()
                && !"sign".equals(name)
                && !"sign_type".equals(name)
                && !"signType".equals(name);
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
