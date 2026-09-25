package com.gnilc.fission.payment.controller;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.vo.PaymentChannelVo;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentQueryService;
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
                .build();
    }

    @Test
    void listDetailCreateAndUpdateRoutesNeverExposeSecrets() throws Exception {
        PaymentChannelVo channel = new PaymentChannelVo();
        channel.setId(7L);
        channel.setTitle("NekPay Nigeria");
        channel.setProvider(PaymentProvider.NEKPAY);
        channel.setCollectionChannelCode("520");
        channel.setTransferChannelCode("521");
        channel.setPriority(7);
        when(channels.getList()).thenReturn(List.of(channel));
        when(channels.getDetail(7L)).thenReturn(channel);
        when(channels.create(any())).thenReturn(8L);
        String body = """
                {"title":"NekPay Nigeria","provider":"nekpay",\
                "collectionChannelCode":"520","transferChannelCode":"521","mchId":"merchant-test",\
                "collectionSecret":"synthetic-collection-secret",\
                "collectionOrderQuerySecret":"synthetic-collection-query-secret",\
                "transferSecret":"synthetic-transfer-secret",\
                "transferOrderQuerySecret":"synthetic-transfer-query-secret",\
                "mchBalanceQuerySecret":"synthetic-balance-query-secret",\
                "priority":8,"enabled":true}
                """;

        mvc.perform(post("/payment-channel/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("NekPay Nigeria"))
                .andExpect(jsonPath("$.data[0].priority").value(7))
                .andExpect(jsonPath("$.data[0].collectionChannelCode").value("520"))
                .andExpect(jsonPath("$.data[0].transferChannelCode").value("521"))
                .andExpect(jsonPath("$.data[0].providerChannelCode").doesNotExist())
                .andExpect(jsonPath("$.data[0].collectionEndpoint").doesNotExist())
                .andExpect(jsonPath("$.data[0].collectionSecret").doesNotExist())
                .andExpect(jsonPath("$.data[0].collectionOrderQuerySecret")
                        .doesNotExist());
        mvc.perform(post("/payment-channel/info/{id}", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.provider").value("nekpay"))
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

        verify(channels).create(org.mockito.ArgumentMatchers.argThat(dto ->
                dto.getPriority().equals(8)
                        && "520".equals(dto.getCollectionChannelCode())
                        && "521".equals(dto.getTransferChannelCode())
                        && "synthetic-collection-query-secret"
                        .equals(dto.getCollectionOrderQuerySecret())));
        verify(channels).update(
                org.mockito.ArgumentMatchers.eq(7L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        dto.getPriority().equals(8)
                                && "520".equals(dto.getCollectionChannelCode())
                                && "521".equals(dto.getTransferChannelCode())
                                && "synthetic-balance-query-secret"
                                .equals(dto.getMchBalanceQuerySecret())));
    }

}
