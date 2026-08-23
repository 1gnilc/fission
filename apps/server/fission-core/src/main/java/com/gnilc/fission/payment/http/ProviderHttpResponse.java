package com.gnilc.fission.payment.http;

import lombok.Value;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Provider 有界响应正文、状态及不含敏感内容的大小和摘要元数据。 */
@Value
public class ProviderHttpResponse {
    int statusCode;
    String body;
    String contentType;
    int bodyBytes;
    String bodySha256;

    /** 从原始字节构造响应，并强制执行严格 UTF-8 解码。 */
    public static ProviderHttpResponse fromBytes(
            int statusCode,
            byte[] body,
            String contentType) throws PaymentProviderTransportException {
        return new ProviderHttpResponse(
                statusCode,
                body == null ? null : decodeUtf8(body),
                contentType,
                body == null ? 0 : body.length,
                body == null ? "none" : sha256(body));
    }

    private static String decodeUtf8(byte[] body)
            throws PaymentProviderTransportException {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(body))
                    .toString();
        } catch (CharacterCodingException exception) {
            throw new PaymentProviderTransportException(
                    "Payment Provider response is not valid UTF-8",
                    exception);
        }
    }

    private static String sha256(byte[] body) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(body);
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
