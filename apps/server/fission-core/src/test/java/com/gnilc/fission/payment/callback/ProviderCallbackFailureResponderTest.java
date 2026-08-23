package com.gnilc.fission.payment.callback;

import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderCallbackFailureResponderTest {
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
