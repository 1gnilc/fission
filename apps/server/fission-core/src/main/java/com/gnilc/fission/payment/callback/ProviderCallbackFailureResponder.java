package com.gnilc.fission.payment.callback;

import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
final class ProviderCallbackFailureResponder {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            ProviderCallbackFailureResponder.class);

    void write(
            PaymentOperation operation,
            String transactionNo,
            int status,
            HttpServletResponse response) {
        try {
            if (response.isCommitted()) {
                return;
            }
            response.setStatus(status);
            response.setContentType("text/plain");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("failure");
        } catch (IOException | RuntimeException exception) {
            LOGGER.error(
                    "Provider callback pre-routing response failed: operation={}, transactionNo={}, status={}, exception={}, reason={}",
                    operation,
                    transactionNo,
                    status,
                    exception.getClass().getSimpleName(),
                    PaymentErrorSanitizer.sanitize(
                            exception.getMessage(), "response write failed"));
        }
    }
}
