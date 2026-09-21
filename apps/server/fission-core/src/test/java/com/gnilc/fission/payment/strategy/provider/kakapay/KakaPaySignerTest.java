package com.gnilc.fission.payment.strategy.provider.kakapay;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KakaPaySignerTest {
    @Test
    void signsTheUnencodedUtf8ValuesWithDirectSecretAndLowercaseMd5() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("z", "é &=");
        fields.put("empty", "");
        fields.put("missing", null);
        fields.put("A", "1");
        fields.put("sign", "excluded");
        KakaPaySigner signer = new KakaPaySigner();

        // Independent MD5 vector for UTF-8 "A=1&z=é &=test-secret".
        String signature = "d460cd09907b0a29a72c2e60ad3af98a";
        assertThat(signer.sign(fields, "test-secret")).isEqualTo(signature);
        assertThat(signer.verify(fields, "test-secret", signature)).isTrue();
        fields.put("A", "2");
        assertThat(signer.verify(fields, "test-secret", signature)).isFalse();
    }
}
