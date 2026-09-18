package com.gnilc.fission.payment.strategy.provider.mchmd5;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** 用固定签名向量约束字段排序、空值参与和密钥拼接；测试输入不能提前被格式化。 */
class MchMd5SignerTest {
    private final MchMd5Signer signer = new MchMd5Signer();

    @Test
    void signMatchesCanonicalVector() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("goods_name", "synthetic-test");
        fields.put("mch_id", "merchant-test-001");
        fields.put("mch_order_no", "TEST-ORDER-0001");
        fields.put("notify_url", "https://callback.example.test/notify");
        fields.put("order_date", "2026-08-18 00:00:00");
        fields.put("pay_type", "TEST-CHANNEL");
        fields.put("trade_amount", "100.00");
        fields.put("sign_type", "MD5");

        assertThat(signer.sign(fields, "synthetic-signing-secret"))
                .isEqualTo("f278d5dff1479c4f7727220d5a318a7f");
    }

    @Test
    void verifyIgnoresSignatureFieldsAndEmptyValues() {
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

    @Test
    void callerCanIncludeASelectedNullFieldAsAnEmptyValue() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("a", "1");
        fields.put("empty", null);

        String signature = signer.sign(
                fields, "secret", Set.of("empty"));

        assertThat(signature).isEqualTo("4f7c8297bd87fb8a36da0c6d8002d33b");
        assertThat(signer.verify(
                fields, "secret", signature, Set.of("empty"))).isTrue();
    }
}
