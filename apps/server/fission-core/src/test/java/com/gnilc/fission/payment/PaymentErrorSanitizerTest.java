package com.gnilc.fission.payment;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

/** 验证支付诊断保留关联身份和因果链，同时避免原始报文、凭据或控制字符进入日志。 */
class PaymentErrorSanitizerTest {
    @Test
    void redactsSecretsAccountsAndLongNumbersFromBoundedDiagnostics() {
        String value = "account=1234567890 secret=merchant-secret "
                + "sign=callback-signature mch_id=merchantABC "
                + "merchantId=merchantXYZ "
                + "\"merchant_id\":\"merchantJSON\"\n" + "x".repeat(500);

        String result = PaymentErrorSanitizer.sanitize(value, "fallback");

        assertThat(result)
                .contains("account=[REDACTED]")
                .contains("secret=[REDACTED]")
                .contains("sign=[REDACTED]")
                .contains("mch_id=[REDACTED]")
                .contains("merchantId=[REDACTED]")
                .contains("merchant_id=[REDACTED]")
                .doesNotContain("1234567890")
                .doesNotContain("merchant-secret")
                .doesNotContain("callback-signature")
                .doesNotContain("merchantABC")
                .doesNotContain("merchantXYZ")
                .doesNotContain("merchantJSON")
                .doesNotContain("\n");
        assertThat(result.codePointCount(0, result.length())).isLessThanOrEqualTo(450);
    }

    @Test
    void usesFallbackForBlankOrControlOnlyDiagnostics() {
        assertThat(PaymentErrorSanitizer.sanitize(" ", "fallback"))
                .isEqualTo("fallback");
        assertThat(PaymentErrorSanitizer.sanitize("\n\t", "fallback"))
                .isEqualTo("fallback");
    }

    @Test
    void redactsQuotedAccountNamesAndCredentialsInUrls() {
        String diagnostic = "accountName=\"Private Customer\" accountNo=short-account "
                + "collectionSecret=private-secret email=private@example.test "
                + "https://user:password@provider.test/pay?sign=hidden-sign&token=hidden-token#hidden-fragment";

        assertThat(PaymentErrorSanitizer.sanitize(diagnostic, "fallback"))
                .contains("https://provider.test/pay")
                .doesNotContain("Private Customer", "short-account", "private-secret",
                        "private@example.test", "user:password", "hidden-sign", "hidden-token", "hidden-fragment");
        assertThat(PaymentErrorSanitizer.endpoint(URI.create(
                "https://user:password@provider.test:8443/pay?token=hidden-token#fragment")))
                .isEqualTo("https://provider.test:8443/pay");
    }

    @Test
    void stackTraceKeepsCausesAndFramesWithoutRawMessagesOrMutation() {
        IllegalArgumentException cause = new IllegalArgumentException("accountName=\"Private Customer\"");
        IllegalStateException failure = new IllegalStateException("secret=hidden-secret", cause);
        failure.addSuppressed(new IllegalArgumentException("sign=hidden-sign"));

        assertThat(PaymentErrorSanitizer.stackTrace(failure))
                .contains("java.lang.IllegalStateException", "Caused by: java.lang.IllegalArgumentException",
                        "Suppressed: java.lang.IllegalArgumentException", "PaymentErrorSanitizerTest.java:")
                .doesNotContain("Private Customer", "hidden-secret", "hidden-sign");
        assertThat(cause.getMessage()).isEqualTo("accountName=\"Private Customer\"");
        assertThat(failure.getCause()).isSameAs(cause);
    }

    @Test
    void jsonFailureReportsLocationWithoutEchoingTheResponseToken() {
        try {
            new ObjectMapper().readTree("{\"result\": privateResponseToken}");
            throw new AssertionError("Malformed JSON must fail");
        } catch (JsonProcessingException exception) {
            assertThat(PaymentErrorSanitizer.stackTrace(exception))
                    .contains("JsonParseException", "line 1", "column")
                    .doesNotContain("privateResponseToken", "\"result\"");
        }
    }

    @Test
    void cyclicCausesDoNotBreakFailureLogging() {
        RuntimeException first = new RuntimeException("first");
        RuntimeException second = new RuntimeException("second", first);
        first.initCause(second);

        assertThat(PaymentErrorSanitizer.stackTrace(first)).contains("CIRCULAR REFERENCE");
    }

    @Test
    void transactionNumbersRemainSearchableWithoutAllowingLogInjection() {
        assertThat(PaymentErrorSanitizer.transactionNo("PT20260915141024317115670"))
                .isEqualTo("PT20260915141024317115670");
        assertThat(PaymentErrorSanitizer.transactionNo("PT123\noutcome=ACCEPTED")).isEqualTo("invalid");
        assertThat(PaymentErrorSanitizer.transactionNo(null)).isEqualTo("missing");
    }
}
