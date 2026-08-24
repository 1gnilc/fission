package com.gnilc.fission.payment.controller;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.vo.PaymentChannelVo;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentQueryService;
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

class PaymentChannelControllerTest {
    private final PaymentChannelService channels = mock(PaymentChannelService.class);
    private final PaymentQueryService queries = mock(PaymentQueryService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new PaymentChannelController(channels, queries))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void listDetailCreateAndUpdateRoutesNeverExposeSecrets() throws Exception {
        PaymentChannelVo channel = new PaymentChannelVo();
        channel.setId(7L);
        channel.setTitle("NekPay Nigeria");
        channel.setProvider(PaymentProvider.NEKPAY);
        when(channels.getList()).thenReturn(List.of(channel));
        when(channels.getDetail(7L)).thenReturn(channel);
        when(channels.create(any())).thenReturn(8L);
        String body = """
                {"title":"NekPay Nigeria","provider":"nekpay",\
                "providerChannelCode":"520","mchId":"merchant-test",\
                "collectionEndpoint":"https://provider.example.test/collection",\
                "collectionSecret":"synthetic-collection-secret",\
                "transferEndpoint":"https://provider.example.test/transfer",\
                "transferSecret":"synthetic-transfer-secret","enabled":true}
                """;

        mvc.perform(post("/payment-channel/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("NekPay Nigeria"))
                .andExpect(jsonPath("$.data[0].collectionSecret").doesNotExist());
        mvc.perform(post("/payment-channel/info/{id}", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.provider").value("nekpay"))
                .andExpect(jsonPath("$.data.transferSecret").doesNotExist());
        mvc.perform(post("/payment-channel/create")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(8));
        mvc.perform(post("/payment-channel/update/{id}", 7)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        verify(channels).create(any());
        verify(channels).update(org.mockito.ArgumentMatchers.eq(7L), any());
    }

    @Test
    void malformedJsonUsesTheErrorEnvelope() throws Exception {
        mvc.perform(post("/payment-channel/create")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }
}
