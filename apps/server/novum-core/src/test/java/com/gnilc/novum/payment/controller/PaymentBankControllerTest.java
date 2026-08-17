package com.gnilc.novum.payment.controller;

import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import com.gnilc.novum.payment.entity.vo.PaymentBankVo;
import com.gnilc.novum.payment.service.PaymentBankService;
import com.gnilc.novum.support.ControllerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentBankControllerTest {
    private final PaymentBankService banks = mock(PaymentBankService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new PaymentBankController(banks))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void listCreateAndUpdateRoutesDelegateTheirContracts() throws Exception {
        PaymentBankVo bank = new PaymentBankVo();
        bank.setId(9L);
        bank.setProvider(PaymentProvider.NEKPAY);
        bank.setBankCode("NGR044");
        when(banks.getList(false)).thenReturn(List.of(bank));
        when(banks.getList(true)).thenReturn(List.of(bank));
        when(banks.create(any())).thenReturn(10L);
        String body = """
                {"provider":"nekpay","providerChannelCode":"520",\
                "name":"Access Bank","bankCode":"NGR044","enabled":true}
                """;

        mvc.perform(post("/payment-bank/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].bankCode").value("NGR044"));
        mvc.perform(post("/payment-bank/enabled"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].provider").value("nekpay"));
        mvc.perform(post("/payment-bank/create")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(10));
        mvc.perform(post("/payment-bank/update/{id}", 9)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        verify(banks).getList(false);
        verify(banks).getList(true);
        verify(banks).create(any());
        verify(banks).update(org.mockito.ArgumentMatchers.eq(9L), any());
    }

    @Test
    void malformedJsonUsesTheErrorEnvelope() throws Exception {
        mvc.perform(post("/payment-bank/create")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }
}
