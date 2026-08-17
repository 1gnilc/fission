package com.gnilc.novum.payment.strategy.nekpay;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NekPayCallbackInputTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void readsJsonBodyAndRedactsSensitiveValuesFromTheLogPayload() {
        String signature = "callback-signature-value";
        MockHttpServletRequest request = request(
                "application/json",
                "{\"mchOrderNo\":\"PT1\",\"amount\":10.00,\"sign\":\""
                        + signature + "\"}");

        NekPayCallbackInput input = NekPayCallbackInput.read(
                request, objectMapper);

        assertThat(input.singleValues())
                .containsEntry("mchOrderNo", "PT1")
                .containsEntry("amount", "10.0")
                .containsEntry("sign", signature);
        assertThat(input.payload())
                .contains("\"sign\":\"[REDACTED]\"")
                .doesNotContain(signature);
        assertThat(input.contentType()).isEqualTo("application/json");
        assertThat(input.truncated()).isFalse();
    }

    @Test
    void readsFormEncodedTextBodyWithoutCollapsingRepeatedFields() {
        MockHttpServletRequest request = request(
                "text/plain; charset=UTF-8",
                "tradeNo=provider%201&tag=first&tag=second&sign=secret-sign");

        NekPayCallbackInput input = NekPayCallbackInput.read(
                request, objectMapper);

        assertThat(input.payload())
                .contains("tradeNo=provider%201")
                .contains("sign=[REDACTED]")
                .doesNotContain("secret-sign");
        assertThatThrownBy(input::singleValues)
                .isInstanceOf(NekPayProtocolException.class)
                .hasMessage("Callback field must have exactly one value");
    }

    private MockHttpServletRequest request(String contentType, String body) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContentType(contentType);
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        return request;
    }
}
