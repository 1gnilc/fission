package com.gnilc.novum.deposit.callback;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class CallbackWrapperTest {
    @Test
    void bodyCanBeReadRepeatedlyWithoutChangingItsBytes() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContentType("application/json");
        request.setContent("{\"txnId\":\"PT1\"}".getBytes(StandardCharsets.UTF_8));

        CallbackWrapper wrapper = new CallbackWrapper(request);

        assertThat(wrapper.getInputStream().readAllBytes())
                .isEqualTo("{\"txnId\":\"PT1\"}".getBytes(StandardCharsets.UTF_8));
        assertThat(wrapper.getReader().readLine()).isEqualTo("{\"txnId\":\"PT1\"}");
        assertThat(wrapper.getCachedBody()).hasSize(15);
        assertThat(wrapper.isTruncated()).isFalse();
    }

    @Test
    void oversizedBodyRetainsOnlyTheFirstSixtyFourKibAndMarksTruncation() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContent(new byte[CallbackWrapper.MAX_BODY_BYTES + 17]);

        CallbackWrapper wrapper = new CallbackWrapper(request);

        assertThat(wrapper.getCachedBody()).hasSize(CallbackWrapper.MAX_BODY_BYTES);
        assertThat(wrapper.getInputStream().readAllBytes())
                .hasSize(CallbackWrapper.MAX_BODY_BYTES);
        assertThat(wrapper.isTruncated()).isTrue();
    }
}
