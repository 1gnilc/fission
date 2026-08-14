package com.gnilc.novum.deposit.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.deposit.entity.vo.PaymentCallbackLogVo;
import com.gnilc.novum.deposit.entity.vo.PaymentCallbackPayloadVo;
import com.gnilc.novum.deposit.service.DepositAdministrationService;
import com.gnilc.novum.support.ControllerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentCallbackLogControllerTest {
    private static final String TXN_ID = "PT20260814010203004000000";
    private final DepositAdministrationService deposits = mock(DepositAdministrationService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new PaymentCallbackLogController(deposits))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void callbackLogAndPayloadRoutesReturnSeparateSafeContracts() throws Exception {
        PaymentCallbackLogVo log = new PaymentCallbackLogVo();
        log.setId(17L);
        when(deposits.getCallbackLogPage(any()))
                .thenReturn(new PageResult<>(List.of(log), 1, 20, 1));
        PaymentCallbackPayloadVo payload = new PaymentCallbackPayloadVo();
        payload.setId(17L);
        payload.setRawBody("{}");
        when(deposits.getCallbackPayload(17L)).thenReturn(payload);

        mvc.perform(post("/payment-callback-log/page")
                        .contentType("application/json")
                        .content("{\"txnId\":\"" + TXN_ID + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].rawBody").doesNotExist());
        mvc.perform(post("/payment-callback-log/payload/{id}", 17L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rawBody").value("{}"));
    }

    @Test
    void malformedAndBusinessInvalidRequestsUseTheErrorEnvelope() throws Exception {
        mvc.perform(post("/payment-callback-log/page")
                        .contentType("application/json").content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        when(deposits.getCallbackPayload(17L))
                .thenThrow(new InvalidArgumentException("Unknown callback log."));
        mvc.perform(post("/payment-callback-log/payload/{id}", 17L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Unknown callback log."));
    }
}
