package com.gnilc.fission.payment.strategy.provider.dxpay;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DxPaySignerTest {
    private final DxPaySigner signer = new DxPaySigner();

    @Test
    void signsSortedRawFieldsWithKeySuffixAndUppercaseMd5() {
        Map<String, String> fields = Map.of(
                "version", "V7", "tran_flow", "PT123",
                "amount", "100.00", "merchant_no", "merchant-test");
        assertThat(signer.sign(fields, "test-secret"))
                .isEqualTo("CB6D45DB89890659A9E76CE67CA131F3");
        assertThat(signer.verify(fields, "test-secret", "CB6D45DB89890659A9E76CE67CA131F3")).isTrue();
        assertThat(signer.verify(fields, "different-secret", "CB6D45DB89890659A9E76CE67CA131F3")).isFalse();
        assertThat(signer.verify(fields, "test-secret", "cb6d45db89890659a9e76ce67ca131f3")).isFalse();
        assertThat(signer.verify(fields, "test-secret", null)).isFalse();
    }

    @Test
    void includesExtensionsAndUtf8WithoutUrlEncodingButExcludesEmptyValuesAndSign() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("z", "0");
        fields.put("a", "空 格");
        fields.put("signType", "MD5");
        fields.put("sign_type", "custom");
        fields.put("empty", "");
        fields.put("absent", null);
        fields.put("sign", "ignored");
        assertThat(signer.sign(fields, "test-secret"))
                .isEqualTo("138C677E55DB887844D7DF58513E9D46");
        fields.put("z", "1");
        assertThat(signer.verify(fields, "test-secret", "138C677E55DB887844D7DF58513E9D46")).isFalse();
    }
}
