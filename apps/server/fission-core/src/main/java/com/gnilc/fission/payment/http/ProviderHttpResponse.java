package com.gnilc.fission.payment.http;

import lombok.Value;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Provider HTTP 响应正文、状态及字节大小和摘要元数据。 */
@Value
public class ProviderHttpResponse {
    /** Provider 返回的 HTTP 状态码，不表示支付业务成功。 */
    int statusCode;
    /** 按严格 UTF-8 解码的完整响应正文；缺失时为 {@code null}，可能包含敏感数据。 */
    String body;
    /** Provider 响应的 Content-Type；未提供时可为 {@code null}。 */
    String contentType;
    /** 原始响应正文的字节数；正文缺失时为零。 */
    int bodyBytes;
    /** 原始响应字节的 SHA-256 十六进制摘要；正文缺失时为 {@code none}。 */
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
