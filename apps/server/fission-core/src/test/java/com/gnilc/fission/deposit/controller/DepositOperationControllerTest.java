package com.gnilc.fission.deposit.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.deposit.entity.vo.AdminDepositDetailVo;
import com.gnilc.fission.deposit.entity.vo.AdminDepositVo;
import com.gnilc.fission.deposit.service.DepositAdministrationService;
import com.gnilc.fission.payment.service.PaymentQueryService;
import com.gnilc.fission.support.ControllerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

class DepositOperationControllerTest {
    private static final String TRANSACTION_NO = "PT20260814010203004000000";
    private final DepositAdministrationService depositAdministrationService = mock(DepositAdministrationService.class);
    private final PaymentQueryService paymentQueryService = mock(PaymentQueryService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new DepositOperationController(depositAdministrationService, paymentQueryService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void adminDepositRoutesReturnTheirOwnContracts() throws Exception {
        AdminDepositVo row = new AdminDepositVo();
        row.setTransactionNo(TRANSACTION_NO);
        when(depositAdministrationService.getPage(any()))
                .thenReturn(new PageResult<>(List.of(row), 1, 10, 1));
        AdminDepositDetailVo detail = new AdminDepositDetailVo();
        detail.setTransactionNo(TRANSACTION_NO);
        detail.setPaymentTransactionId(9L);
        when(depositAdministrationService.getDetail(TRANSACTION_NO)).thenReturn(detail);
        mvc.perform(post("/deposit-admin/page")
                        .contentType("application/json").content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].transactionNo")
                        .value(TRANSACTION_NO));
        mvc.perform(post("/deposit-admin/info/{transactionNo}", TRANSACTION_NO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentTransactionId").value(9))
                .andExpect(jsonPath("$.data.mchId").doesNotExist())
                .andExpect(jsonPath("$.data.endpoint").doesNotExist())
                .andExpect(jsonPath("$.data.secret").doesNotExist());
        mvc.perform(post("/deposit-admin/complete/{transactionNo}", TRANSACTION_NO)
                        .contentType("application/json")
                        .content("{\"amount\":\"100.123456\","
                                + "\"reason\":\"Bank confirmation\"}"))
                .andExpect(status().isOk());
        verify(depositAdministrationService).complete(
                org.mockito.ArgumentMatchers.eq(TRANSACTION_NO), any());
    }

    @Test
    void malformedAndBusinessInvalidRequestsUseTheErrorEnvelope() throws Exception {
        mvc.perform(post("/deposit-admin/complete/{transactionNo}", TRANSACTION_NO)
                        .contentType("application/json").content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        when(depositAdministrationService.getDetail(TRANSACTION_NO))
                .thenThrow(new InvalidArgumentException("Unknown deposit."));
        mvc.perform(post("/deposit-admin/info/{transactionNo}", TRANSACTION_NO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Unknown deposit."));
    }
}
