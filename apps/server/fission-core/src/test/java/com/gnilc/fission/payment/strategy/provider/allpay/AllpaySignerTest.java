package com.gnilc.fission.payment.strategy.provider.allpay;

import org.junit.jupiter.api.Test;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

class AllpaySignerTest {
    @Test
    void matchesIndependentUtf8Md5VectorAndExcludesOnlyDocumentedValues() {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("orderId", "TEST123");
        fields.put("amount", "500.00");
        fields.put("timestamp", 1751013498926L);
        fields.put("sign", "ignored");
        fields.put("missing", null);
        fields.put("blank", " \t\n\u3000");
        fields.put("array", List.of("not-signed"));
        AllpaySigner signer = new AllpaySigner();
        assertThat(signer.sign(fields, "test-secret")).isEqualTo("83d8c223909bda7ed40f8138c98a1626");
        fields.put("extension", "retained");
        assertThat(signer.sign(fields, "test-secret")).isNotEqualTo("83d8c223909bda7ed40f8138c98a1626");
        assertThat(signer.verify(fields, "test-secret", "INVALID")).isFalse();
    }
}
