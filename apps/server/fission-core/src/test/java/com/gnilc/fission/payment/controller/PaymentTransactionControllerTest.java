package com.gnilc.fission.payment.controller;

import com.gnilc.fission.payment.entity.vo.PaymentTransactionDataVo;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.support.ControllerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentTransactionControllerTest {
    private final PaymentTransactionService paymentTransactionService =
            mock(PaymentTransactionService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new PaymentTransactionController(
                                paymentTransactionService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void returnsRawDataOnlyFromTheDedicatedNoCacheRoute() throws Exception {
        when(paymentTransactionService.getData(9L)).thenReturn(
                new PaymentTransactionDataVo(
                        "account=1234567890&sign=request-signature",
                        "respCode=SUCCESS&sign=response-signature"));

        mvc.perform(post("/payment-transaction/data/{id}", 9))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Cache-Control",
                        "no-store, no-cache, must-revalidate, max-age=0"))
                .andExpect(header().string("Pragma", "no-cache"))
                .andExpect(jsonPath("$.data.requestData").value(
                        "account=1234567890&sign=request-signature"))
                .andExpect(jsonPath("$.data.responseData").value(
                        "respCode=SUCCESS&sign=response-signature"));
        verify(paymentTransactionService).getData(9L);
    }
}
