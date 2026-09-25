package com.gnilc.fission.payment;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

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
    void loggingKeepsCauseLocationsWithoutPayloadsOrSignedUrls() {
        var cause = new IllegalArgumentException("raw bank response contains unlabelled-secret and https://provider.test?sign=abc");
        var failure = new RuntimeException("another unlabelled-secret", cause);
        failure.addSuppressed(new IllegalStateException("suppressed-secret"));
        Throwable safe = PaymentErrorSanitizer.forLogging(failure);
        var writer = new java.io.StringWriter();
        safe.printStackTrace(new java.io.PrintWriter(writer));

        assertThat(safe.getStackTrace()).isEqualTo(failure.getStackTrace());
        assertThat(safe.getCause().getStackTrace()).isEqualTo(cause.getStackTrace());
        assertThat(writer.toString()).contains("java.lang.RuntimeException", "java.lang.IllegalArgumentException")
                .doesNotContain("unlabelled-secret", "suppressed-secret", "https://provider.test", "sign=abc");
        assertThat(failure.getMessage()).isEqualTo("another unlabelled-secret");
    }

    @Test
    void usesFallbackForBlankOrControlOnlyDiagnostics() {
        assertThat(PaymentErrorSanitizer.sanitize(" ", "fallback"))
                .isEqualTo("fallback");
        assertThat(PaymentErrorSanitizer.sanitize("\n\t", "fallback"))
                .isEqualTo("fallback");
    }
}
