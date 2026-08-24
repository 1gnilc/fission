package com.gnilc.fission.payment.controller;

import com.gnilc.fission.payment.entity.vo.PaymentBankImportVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankVo;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.support.ControllerTestSupport;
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
    private final PaymentBankService paymentBankService =
            mock(PaymentBankService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new PaymentBankController(paymentBankService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void listCreateUpdateAndImportRoutesDelegateTheirContracts() throws Exception {
        PaymentBankVo bank = new PaymentBankVo();
        bank.setId(9L);
        bank.setBankCode("NGR044");
        bank.setChannelTags(List.of(1L, 3L));
        when(paymentBankService.getList(false)).thenReturn(List.of(bank));
        when(paymentBankService.getList(true)).thenReturn(List.of(bank));
        when(paymentBankService.create(any())).thenReturn(10L);
        when(paymentBankService.importBanks(any()))
                .thenReturn(new PaymentBankImportVo(1, 2, 3));
        String body = """
                {"name":"Access Bank","bankCode":"NGR044",\
                "channelTags":["1","3"],"enabled":true}
                """;

        mvc.perform(post("/payment-bank/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].bankCode").value("NGR044"));
        mvc.perform(post("/payment-bank/enabled"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].channelTags[1]").value(3));
        mvc.perform(post("/payment-bank/create")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(10));
        mvc.perform(post("/payment-bank/update/{id}", 9)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mvc.perform(post("/payment-bank/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"channelTags":["1"],"banks":[
                                  {"name":"Access Bank","bankCode":"NGR044"}
                                ]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mergedCount").value(2));

        verify(paymentBankService).getList(false);
        verify(paymentBankService).getList(true);
        verify(paymentBankService).create(any());
        verify(paymentBankService).update(
                org.mockito.ArgumentMatchers.eq(9L), any());
        verify(paymentBankService).importBanks(any());
    }

    @Test
    void malformedJsonUsesTheErrorEnvelope() throws Exception {
        mvc.perform(post("/payment-bank/create")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }
}
