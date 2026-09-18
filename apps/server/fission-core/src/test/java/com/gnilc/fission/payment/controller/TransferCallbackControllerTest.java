package com.gnilc.fission.payment.controller;

import com.gnilc.fission.payment.callback.TransferCallbackRouter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 验证代付回调保留原始 Servlet 交换，控制器不提前解析报文或再包一层业务响应。 */
class TransferCallbackControllerTest {
    private static final String TRANSACTION_NO = "PT20260814010203004000000";
    private final TransferCallbackRouter callbacks =
            mock(TransferCallbackRouter.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                new TransferCallbackController(callbacks)).build();
    }

    @Test
    void getAndPostPassTheRawServletExchangeToTheTransferRouter()
            throws Exception {
        mvc.perform(get("/provider-callback/transfer/{transactionNo}",
                        TRANSACTION_NO))
                .andExpect(status().isOk());
        mvc.perform(post("/provider-callback/transfer/{transactionNo}",
                        TRANSACTION_NO))
                .andExpect(status().isOk());

        verify(callbacks, times(2)).handle(
                eq(TRANSACTION_NO),
                any(HttpServletRequest.class),
                any(HttpServletResponse.class));
    }
}
