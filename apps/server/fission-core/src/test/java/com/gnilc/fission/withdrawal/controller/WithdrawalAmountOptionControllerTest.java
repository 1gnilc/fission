package com.gnilc.fission.withdrawal.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.fission.support.ControllerTestSupport;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalAmountOptionVo;
import com.gnilc.fission.withdrawal.service.WithdrawalAmountOptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WithdrawalAmountOptionControllerTest {
    private final WithdrawalAmountOptionService withdrawalAmountOptionService =
            mock(WithdrawalAmountOptionService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                new WithdrawalAmountOptionController(withdrawalAmountOptionService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void managementRoutesExposeTheAscendingResourceAndTypedInput() throws Exception {
        WithdrawalAmountOptionVo option = new WithdrawalAmountOptionVo();
        option.setId(7L);
        option.setAmount(new BigDecimal("3000.000000"));
        when(withdrawalAmountOptionService.getList()).thenReturn(List.of(option));

        mvc.perform(post("/withdrawal-amount-option/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].amount").value("3000.00"));
        mvc.perform(post("/withdrawal-amount-option/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":\"5000.00\"}"))
                .andExpect(status().isOk());

        verify(withdrawalAmountOptionService).create(org.mockito.ArgumentMatchers.argThat(value ->
                "5000.00".equals(value.getAmount())));
    }

    @Test
    void malformedAndBusinessInvalidRequestsUseTheErrorEnvelope() throws Exception {
        mvc.perform(post("/withdrawal-amount-option/create")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        when(withdrawalAmountOptionService.create(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new InvalidArgumentException("Invalid amount option."));
        mvc.perform(post("/withdrawal-amount-option/create")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Invalid amount option."));
    }
}
