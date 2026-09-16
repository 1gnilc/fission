package com.gnilc.fission.payment.callback;

import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import org.junit.jupiter.api.Test;
import ch.qos.logback.classic.Level;
import com.gnilc.fission.payment.PaymentLogCapture;
import java.io.IOException;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.doThrow;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderCallbackFailureResponderTest {
    @Test
    void committedResponseIsReportedAsSkippedWithoutAnotherWrite() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(202);
        response.setCommitted(true);
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            new ProviderCallbackFailureResponder().write(PaymentOperation.COLLECTION, "PT1", 404, response);
            assertThat(capture.messages(Level.WARN)).singleElement().asString()
                    .contains("event=payment.callback.routing.ack.skipped", "RESPONSE_ALREADY_COMMITTED");
            assertThat(capture.messages()).doesNotContain("ack.completed");
        }
        assertThat(response.getStatus()).isEqualTo(202);
        assertThat(response.getContentAsByteArray()).isEmpty();
    }

    @Test
    void responseWriteFailureIncludesSanitizedStack() throws Exception {
        MockHttpServletResponse response = spy(new MockHttpServletResponse());
        doThrow(new IOException("connection closed secret=hidden-secret")).when(response).getWriter();
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            new ProviderCallbackFailureResponder().write(PaymentOperation.COLLECTION, "PT1", 404, response);
            assertThat(capture.messages(Level.ERROR)).singleElement().asString()
                    .contains("event=payment.callback.routing.ack.failed", "connection closed", "java.io.IOException")
                    .doesNotContain("hidden-secret");
        }
    }

    @Test
    void writesTheGenericPreRoutingFailureResponse() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        new ProviderCallbackFailureResponder().write(
                PaymentOperation.COLLECTION, "PT1", 404, response);

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getContentType()).startsWith("text/plain");
        assertThat(response.getContentAsString()).isEqualTo("failure");
    }
}
