package com.gnilc.novum.deposit.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.deposit.entity.vo.AdminDepositDetailVo;
import com.gnilc.novum.deposit.entity.vo.AdminDepositVo;
import com.gnilc.novum.deposit.service.DepositAdministrationService;
import com.gnilc.novum.support.ControllerTestSupport;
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
    private static final String TXN_ID = "PT20260814010203004000000";
    private final DepositAdministrationService deposits = mock(DepositAdministrationService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new DepositOperationController(deposits))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void adminDepositRoutesReturnTheirOwnContracts() throws Exception {
        AdminDepositVo row = new AdminDepositVo();
        row.setTxnId(TXN_ID);
        when(deposits.getPage(any()))
                .thenReturn(new PageResult<>(List.of(row), 1, 10, 1));
        AdminDepositDetailVo detail = new AdminDepositDetailVo();
        detail.setTxnId(TXN_ID);
        when(deposits.getDetail(TXN_ID)).thenReturn(detail);
        mvc.perform(post("/deposit-admin/page")
                        .contentType("application/json").content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].txnId").value(TXN_ID));
        mvc.perform(post("/deposit-admin/info/{txnId}", TXN_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.secret").doesNotExist());
        mvc.perform(post("/deposit-admin/complete/{txnId}", TXN_ID)
                        .contentType("application/json")
                        .content("{\"reason\":\"Bank confirmation\"}"))
                .andExpect(status().isOk());
        verify(deposits).complete(org.mockito.ArgumentMatchers.eq(TXN_ID), any());
    }

    @Test
    void malformedAndBusinessInvalidRequestsUseTheErrorEnvelope() throws Exception {
        mvc.perform(post("/deposit-admin/complete/{txnId}", TXN_ID)
                        .contentType("application/json").content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        when(deposits.getDetail(TXN_ID))
                .thenThrow(new InvalidArgumentException("Unknown deposit."));
        mvc.perform(post("/deposit-admin/info/{txnId}", TXN_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Unknown deposit."));
    }
}
