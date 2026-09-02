package com.gnilc.fission.withdrawal.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.fission.support.ControllerTestSupport;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalAccountVo;
import com.gnilc.fission.withdrawal.service.WithdrawalAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WithdrawalAccountControllerTest {
    private final WithdrawalAccountService withdrawalAccountService = mock(WithdrawalAccountService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new WithdrawalAccountController(withdrawalAccountService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void customerRoutesExposeOneNullableAccountAndOneBindOperation() throws Exception {
        WithdrawalAccountVo account = new WithdrawalAccountVo();
        account.setId(9L);
        account.setAccountNumber("AB1234");
        when(withdrawalAccountService.getCurrent()).thenReturn(account);

        mvc.perform(post("/withdrawal-account/query"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountNumber").value("AB1234"));
        mvc.perform(post("/withdrawal-account/bind")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountHolder":"Amina Bello","accountNumber":"AB1234",
                                 "paymentBankId":44,"paymentPassword":"123456"}
                """))
                .andExpect(status().isOk());

        verify(withdrawalAccountService).bindCurrent(org.mockito.ArgumentMatchers.argThat(dto ->
                "123456".equals(dto.getPaymentPassword())
                        && Long.valueOf(44L).equals(dto.getPaymentBankId())));
    }

    @Test
    void mutationRejectsAnUnreadableRequestBody() throws Exception {
        mvc.perform(post("/withdrawal-account/bind")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void businessInvalidMutationUsesTheErrorEnvelope() throws Exception {
        doThrow(new InvalidArgumentException("Invalid account."))
                .when(withdrawalAccountService).bindCurrent(org.mockito.ArgumentMatchers.any());

        mvc.perform(post("/withdrawal-account/bind")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Invalid account."));
    }
}
