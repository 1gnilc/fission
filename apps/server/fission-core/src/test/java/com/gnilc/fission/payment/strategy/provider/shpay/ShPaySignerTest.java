package com.gnilc.fission.payment.strategy.provider.shpay;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/** 固定 SHPay 直接追加密钥的签名格式，防止误用 MCH-MD5 的 key 参数规则。 */
class ShPaySignerTest {
    private final ShPaySigner signer = new ShPaySigner();

    @Test
    void signsSortedFieldsByAppendingTheSecretDirectly() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("b", "two");
        fields.put("sign", "ignored");
        fields.put("empty", "");
        fields.put("a", "1");

        assertThat(signer.sign(fields, "SECRET"))
                .isEqualTo("724B784BD7FC6F973E40A311C293ABE5");
    }

    @Test
    void verifiesHexadecimalSignaturesWithoutCaseSensitivity() {
        Map<String, String> fields = Map.of("a", "1", "b", "two");

        assertThat(signer.verify(
                fields,
                "SECRET",
                "724b784bd7fc6f973e40a311c293abe5")).isTrue();
    }

    @Test
    void signingDistinguishesMissingFieldsFromMissingSecret() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> signer.sign(null, "sensitive-secret"))
                .withMessage("SHPay signing fields are missing")
                .withMessageNotContaining("sensitive-secret");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> signer.sign(Map.of("amount", "10"), null))
                .withMessage("SHPay signing Secret is missing");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> signer.sign(Map.of("amount", "10"), ""))
                .withMessage("SHPay signing Secret is missing");
    }
}
