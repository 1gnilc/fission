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
    private final PaymentChannelService paymentChannelService = mock(PaymentChannelService.class);
    private final PaymentQueryService paymentQueryService = mock(PaymentQueryService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new PaymentChannelController(paymentChannelService, paymentQueryService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void listDetailCreateAndUpdateRoutesNeverExposeSecrets() throws Exception {
        PaymentChannelVo channel = new PaymentChannelVo();
        channel.setId(7L);
        channel.setTitle("NekPay Nigeria");
        channel.setProvider(PaymentProvider.NEKPAY);
        channel.setCollectionOrderQueryEndpoint(
                "https://provider.example.test/query/collection");
        channel.setTransferOrderQueryEndpoint(
                "https://provider.example.test/query/transfer");
        channel.setMchBalanceQueryEndpoint(
                "https://provider.example.test/query/balance");
        channel.setPriority(7);
        when(paymentChannelService.getList()).thenReturn(List.of(channel));
        when(paymentChannelService.getDetail(7L)).thenReturn(channel);
        when(paymentChannelService.create(any())).thenReturn(8L);
        String body = """
                {"title":"NekPay Nigeria","provider":"nekpay",\
                "providerChannelCode":"520","mchId":"merchant-test",\
                "collectionEndpoint":"https://provider.example.test/collection",\
                "collectionSecret":"synthetic-collection-secret",\
                "collectionOrderQueryEndpoint":"https://provider.example.test/query/collection",\
                "collectionOrderQuerySecret":"synthetic-collection-query-secret",\
                "transferEndpoint":"https://provider.example.test/transfer",\
                "transferSecret":"synthetic-transfer-secret",\
                "transferOrderQueryEndpoint":"https://provider.example.test/query/transfer",\
                "transferOrderQuerySecret":"synthetic-transfer-query-secret",\
                "mchBalanceQueryEndpoint":"https://provider.example.test/query/balance",\
                "mchBalanceQuerySecret":"synthetic-balance-query-secret",\
                "priority":8,"enabled":true}
                """;

        mvc.perform(post("/payment-channel/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("NekPay Nigeria"))
                .andExpect(jsonPath("$.data[0].priority").value(7))
                .andExpect(jsonPath("$.data[0].collectionOrderQueryEndpoint")
                        .value("https://provider.example.test/query/collection"))
                .andExpect(jsonPath("$.data[0].collectionSecret").doesNotExist())
                .andExpect(jsonPath("$.data[0].collectionOrderQuerySecret")
                        .doesNotExist());
        mvc.perform(post("/payment-channel/info/{id}", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.provider").value("nekpay"))
                .andExpect(jsonPath("$.data.mchBalanceQueryEndpoint")
                        .value("https://provider.example.test/query/balance"))
                .andExpect(jsonPath("$.data.transferSecret").doesNotExist())
                .andExpect(jsonPath("$.data.transferOrderQuerySecret")
                        .doesNotExist())
                .andExpect(jsonPath("$.data.mchBalanceQuerySecret")
                        .doesNotExist());
        mvc.perform(post("/payment-channel/create")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(8));
        mvc.perform(post("/payment-channel/update/{id}", 7)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        verify(paymentChannelService).create(org.mockito.ArgumentMatchers.argThat(dto ->
                dto.getPriority().equals(8)
                        && "https://provider.example.test/query/collection"
                        .equals(dto.getCollectionOrderQueryEndpoint())
                        && "synthetic-collection-query-secret"
                        .equals(dto.getCollectionOrderQuerySecret())));
        verify(paymentChannelService).update(
                org.mockito.ArgumentMatchers.eq(7L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        dto.getPriority().equals(8)
                                && "https://provider.example.test/query/transfer"
                                .equals(dto.getTransferOrderQueryEndpoint())
                                && "synthetic-balance-query-secret"
                                .equals(dto.getMchBalanceQuerySecret())));
    }

    @Test
    void malformedJsonUsesTheErrorEnvelope() throws Exception {
        mvc.perform(post("/payment-channel/create")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }
}
