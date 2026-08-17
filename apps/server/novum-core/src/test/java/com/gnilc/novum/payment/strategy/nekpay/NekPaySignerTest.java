package com.gnilc.novum.payment.strategy.nekpay;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NekPaySignerTest {
    private final NekPaySigner signer = new NekPaySigner();

    @Test
    void signMatchesASyntheticCanonicalVector() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("goods_name", "synthetic-test");
        fields.put("mch_id", "merchant-test-001");
        fields.put("mch_order_no", "TEST-ORDER-0001");
        fields.put("notify_url", "https://callback.example.test/notify");
        fields.put("order_date", "2026-08-18 00:00:00");
        fields.put("pay_type", "TEST-CHANNEL");
        fields.put("trade_amount", "100.00");
        fields.put("sign_type", "MD5");

        String result = signer.sign(fields, "synthetic-signing-secret");

        assertThat(result).isEqualTo("f278d5dff1479c4f7727220d5a318a7f");
    }

    @Test
    void verifyIgnoresSignatureFieldsAndBlankValues() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("b", "2");
        fields.put("a", "1");
        fields.put("empty", "");
        fields.put("signType", "MD5");
        String signature = signer.sign(fields, "secret");
        fields.put("sign", signature);

        assertThat(signer.verify(fields, "secret", signature)).isTrue();
        assertThat(signer.verify(fields, "other", signature)).isFalse();
    }
}
