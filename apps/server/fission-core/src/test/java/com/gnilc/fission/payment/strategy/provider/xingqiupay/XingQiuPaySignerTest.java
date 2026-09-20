package com.gnilc.fission.payment.strategy.provider.xingqiupay;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class XingQiuPaySignerTest {
    private final XingQiuPaySigner signer = new XingQiuPaySigner();

    @Test
    void usesThePublishedRequestOrderAndLowercaseSha256() {
        assertThat(signer.signRequest("APP001", "sk_test", "1771585830", "test-nonce", "{\"amount\":\"10.5\"}"))
                .isEqualTo("c07ac4488febca636b16c94a5c813a971bb52e047deb033e6738861ca090de65");
    }

    @Test
    void callbackSignsExactUtf8BytesIncludingWhitespaceAndFieldOrder() {
        String body = " {\"amount\":\"10.5\", \"name\":\"名字\"}\n";
        String signature = "8a7990a8f71b9b61caf7d56c0e3f5ed3e97a308ac143a95acf105eade2bee3f1";
        assertThat(signer.verifyCallback(body.getBytes(StandardCharsets.UTF_8), "sk_test", "1771585830", signature)).isTrue();
        assertThat(signer.verifyCallback(body.strip().getBytes(StandardCharsets.UTF_8), "sk_test", "1771585830", signature)).isFalse();
        assertThat(signer.verifyCallback(body.getBytes(StandardCharsets.UTF_8), "wrong-key", "1771585830", signature)).isFalse();
        assertThat(signer.verifyCallback(body.getBytes(StandardCharsets.UTF_8), "sk_test", "1771585831", signature)).isFalse();
        assertThat(signer.verifyCallback(body.getBytes(StandardCharsets.UTF_8), "sk_test", "1771585830", "invalid")).isFalse();
    }
}
