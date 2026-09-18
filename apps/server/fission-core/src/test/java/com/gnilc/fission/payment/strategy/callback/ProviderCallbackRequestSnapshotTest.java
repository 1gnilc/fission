package com.gnilc.fission.payment.strategy.callback;

import com.fasterxml.jackson.databind.ObjectMapper;
import ch.qos.logback.classic.Level;
import com.gnilc.fission.payment.PaymentLogCapture;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 验证验签字段、重复字段和脱敏审计副本的分离，不把解析或编码失败当作正常空报文。 */
class ProviderCallbackRequestSnapshotTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void capturesJsonAndRedactsAccountData() throws Exception {
        String signature = "callback-signature-value";
        MockHttpServletRequest request = request(
                "application/json",
                "{\"mchOrderNo\":\"PT1\",\"amount\":10.00,\"sign\":\""
                        + signature
                        + "\",\"receive_account\":\"0000000000\"}");

        ProviderCallbackRequestSnapshot snapshot =
                ProviderCallbackRequestSnapshot.capture(
                        request, objectMapper, "PT-test");

        assertThat(snapshot.requireSingleValueFields())
                .containsEntry("mchOrderNo", "PT1")
                .containsEntry("amount", "10.0")
                .containsEntry("sign", signature)
                .containsEntry("receive_account", "0000000000");
        assertThat(snapshot.getSanitizedPayload())
                .contains("\"sign\":\"[REDACTED]\"")
                .contains("\"receive_account\":\"[REDACTED]\"")
                .doesNotContain(signature)
                .doesNotContain("0000000000");
    }

    @Test
    void preservesDuplicateFormFieldsForValidation() throws Exception {
        MockHttpServletRequest request = request(
                "text/plain; charset=UTF-8",
                "tradeNo=provider%201&tag=first&tag=second&sign=callback-sign");

        ProviderCallbackRequestSnapshot snapshot =
                ProviderCallbackRequestSnapshot.capture(
                        request, objectMapper, "PT-test");

        assertThatThrownBy(snapshot::requireSingleValueFields)
                .isInstanceOf(InvalidPaymentCallbackException.class)
                .hasMessage("CALLBACK_FIELD_VALUE_COUNT_INVALID field=tag count=2");
    }

    @Test
    void rejectsDuplicateJsonFields() throws Exception {
        MockHttpServletRequest request = request(
                "application/json",
                "{\"mchOrderNo\":\"PT1\",\"mchOrderNo\":\"PT2\"}");

        ProviderCallbackRequestSnapshot snapshot =
                ProviderCallbackRequestSnapshot.capture(
                        request, objectMapper, "PT-test");

        assertThatThrownBy(snapshot::requireSingleValueFields)
                .isInstanceOf(InvalidPaymentCallbackException.class)
                .hasMessage("CALLBACK_PAYLOAD_INVALID");
    }

    @Test
    void unsupportedContentTypeBecomesAnInvalidSnapshot() throws Exception {
        MockHttpServletRequest request = request(
                "application/octet-stream", "binary");

        ProviderCallbackRequestSnapshot snapshot =
                ProviderCallbackRequestSnapshot.capture(
                        request, objectMapper, "PT-test");

        assertThatThrownBy(snapshot::requireSingleValueFields)
                .isInstanceOf(InvalidPaymentCallbackException.class)
                .hasMessage("CALLBACK_CONTENT_TYPE_UNSUPPORTED");
    }

    @Test
    void formOnlyFieldsRejectAnOtherwiseValidJsonPayload() throws Exception {
        MockHttpServletRequest request = request(
                "application/json", "{\"orderNo\":\"PT1\"}");
        ProviderCallbackRequestSnapshot snapshot =
                ProviderCallbackRequestSnapshot.capture(
                        request, objectMapper, "PT-test");

        assertThatThrownBy(snapshot::requireFormSingleValueFields)
                .isInstanceOf(InvalidPaymentCallbackException.class)
                .hasMessage("CALLBACK_CONTENT_TYPE_UNSUPPORTED");
    }

    @Test
    void formOnlyFieldsAllowMissingContentTypeWithUniqueParameters()
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.addParameter("orderNo", "PT1");
        ProviderCallbackRequestSnapshot snapshot =
                ProviderCallbackRequestSnapshot.capture(
                        request, objectMapper, "PT-test");

        assertThat(snapshot.requireFormSingleValueFields())
                .containsEntry("orderNo", "PT1")
                .hasSize(1);
    }

    @Test
    void malformedJsonReportsLocationWithoutEchoingRawContent() throws Exception {
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            ProviderCallbackRequestSnapshot snapshot = ProviderCallbackRequestSnapshot.capture(
                    request("application/json", "{\"secret\":\"hidden-secret\",\"sign\":unquoted-sensitive-token}"),
                    objectMapper, "PT-test");
            assertThat(snapshot.getValidationErrorCode()).isEqualTo("CALLBACK_PAYLOAD_INVALID");
            assertThat(capture.messages(Level.WARN)).singleElement().asString()
                    .contains("transactionNo=PT-test", "phase=REQUEST_PARSE", "line 1", "column")
                    .doesNotContain("hidden-secret", "unquoted-sensitive-token");
        }
    }

    @Test
    void malformedUtf8ReportsDecodeFailure() throws Exception {
        MockHttpServletRequest request = request("application/json", "");
        request.setContent(new byte[]{(byte) 0xc3, 0x28});
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            ProviderCallbackRequestSnapshot snapshot = ProviderCallbackRequestSnapshot.capture(request, objectMapper, "PT-test");
            assertThat(snapshot.getValidationErrorCode()).isEqualTo("CALLBACK_PAYLOAD_NOT_UTF8");
            assertThat(capture.messages()).contains("phase=REQUEST_DECODE", "receivedBytes=2");
        }
    }

    private MockHttpServletRequest request(String contentType, String body) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContentType(contentType);
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        return request;
    }
}
