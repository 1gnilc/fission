package com.gnilc.fission.payment.strategy.callback;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProviderCallbackRequestSnapshotTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void preservesExactBodyForSignatureWithoutExposingItInDiagnostics() throws Exception {
        String body = " {\"amount\":\"10.50\", \"sign\":\"sensitive-value\"}\n";
        var snapshot = ProviderCallbackRequestSnapshot.capture(request("application/json", body), objectMapper);
        assertThat(snapshot.requireRawBody()).isEqualTo(body.getBytes(StandardCharsets.UTF_8));
        byte[] returned = snapshot.requireRawBody();
        returned[0] = 0;
        assertThat(snapshot.requireRawBody()).isEqualTo(body.getBytes(StandardCharsets.UTF_8));
        assertThat(snapshot.getSanitizedPayload()).doesNotContain("sensitive-value");
        assertThat(snapshot.toString()).doesNotContain("sensitive-value");
    }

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
                        request, objectMapper);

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

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"accountNo", "destinationAccountNumber"})
    void redactsAllpayRecipientAccountFromDiagnostics(String field) throws Exception {
        var snapshot = ProviderCallbackRequestSnapshot.capture(request("application/json",
                "{\"" + field + "\":\"0123456789\",\"sign\":\"test-sign\"}"), objectMapper);
        assertThat(snapshot.requireSingleValueFields()).containsEntry(field, "0123456789");
        assertThat(snapshot.getSanitizedPayload()).doesNotContain("0123456789", "test-sign");
    }

    @Test
    void preservesDuplicateFormFieldsForValidation() throws Exception {
        MockHttpServletRequest request = request(
                "text/plain; charset=UTF-8",
                "tradeNo=provider%201&tag=first&tag=second&sign=callback-sign");

        ProviderCallbackRequestSnapshot snapshot =
                ProviderCallbackRequestSnapshot.capture(
                        request, objectMapper);

        assertThatThrownBy(snapshot::requireSingleValueFields)
                .isInstanceOf(InvalidPaymentCallbackException.class)
                .hasMessage("CALLBACK_FIELD_VALUE_COUNT_INVALID");
    }

    @Test
    void rejectsDuplicateJsonFields() throws Exception {
        MockHttpServletRequest request = request(
                "application/json",
                "{\"mchOrderNo\":\"PT1\",\"mchOrderNo\":\"PT2\"}");

        ProviderCallbackRequestSnapshot snapshot =
                ProviderCallbackRequestSnapshot.capture(
                        request, objectMapper);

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
                        request, objectMapper);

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
                        request, objectMapper);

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
                        request, objectMapper);

        assertThat(snapshot.requireFormSingleValueFields())
                .containsEntry("orderNo", "PT1")
                .hasSize(1);
    }

    private MockHttpServletRequest request(String contentType, String body) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContentType(contentType);
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        return request;
    }
}
