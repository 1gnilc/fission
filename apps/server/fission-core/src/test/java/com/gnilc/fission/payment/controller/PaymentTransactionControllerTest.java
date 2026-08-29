package com.gnilc.fission.payment.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.entity.vo.PaymentTransactionDataVo;
import com.gnilc.fission.payment.entity.vo.PaymentTransactionVo;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.support.ControllerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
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
    void pageReturnsOnlyTheSafePaymentTransactionProjection() throws Exception {
        PaymentTransactionVo row = new PaymentTransactionVo();
        row.setId(9L);
        row.setTransactionNo("PT20260828010203004000000");
        row.setType(PaymentTransactionType.WITHDRAWAL);
        row.setRefId(44L);
        row.setOperation(PaymentOperation.TRANSFER);
        row.setAmount(new BigDecimal("990.00"));
        row.setStatus(PaymentTransactionStatus.COMPLETED);
        row.setChannelTitle("Primary");
        row.setProvider(PaymentProvider.SHPAY);
        row.setAppId("app-7");
        row.setProviderTransactionNo("SP-88");
        row.setInitiatedAt(Instant.parse("2026-08-28T01:02:03Z"));
        when(paymentTransactionService.getPage(any())).thenReturn(
                new PageResult<>(List.of(row), 1, 20, 1));

        mvc.perform(post("/payment-transaction/page")
                        .contentType("application/json")
                        .content("""
                                {
                                  "currentPage": 1,
                                  "pageSize": 20,
                                  "type": "WITHDRAWAL",
                                  "provider": "shpay"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].transactionNo")
                        .value("PT20260828010203004000000"))
                .andExpect(jsonPath("$.data.list[0].provider")
                        .value("shpay"))
                .andExpect(jsonPath("$.data.list[0].appId").value("app-7"))
                .andExpect(jsonPath("$.data.list[0].endpoint").doesNotExist())
                .andExpect(jsonPath("$.data.list[0].mchId").doesNotExist())
                .andExpect(jsonPath("$.data.list[0].secret").doesNotExist())
                .andExpect(jsonPath("$.data.list[0].requestData")
                        .doesNotExist())
                .andExpect(jsonPath("$.data.list[0].responseData")
                        .doesNotExist());

        verify(paymentTransactionService).getPage(
                org.mockito.ArgumentMatchers.argThat(dto ->
                        dto.getType() == PaymentTransactionType.WITHDRAWAL
                                && dto.getProvider() == PaymentProvider.SHPAY));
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
