package com.gnilc.novum.withdrawal.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.novum.support.ControllerTestSupport;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalAccountVo;
import com.gnilc.novum.withdrawal.service.WithdrawalAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WithdrawalAccountControllerTest {
    private final WithdrawalAccountService accounts = mock(WithdrawalAccountService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                new WithdrawalAccountController(accounts))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void customerAccountRoutesDelegateTheCustomerScopedContracts() throws Exception {
        WithdrawalAccountVo account = new WithdrawalAccountVo();
        account.setId(9L);
        account.setAccountNumber("AB1234");
        when(accounts.getList()).thenReturn(List.of(account));
        when(accounts.create(org.mockito.ArgumentMatchers.any())).thenReturn(10L);

        mvc.perform(post("/withdrawal-account/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].accountNumber").value("AB1234"));
        mvc.perform(post("/withdrawal-account/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountHolder":"Amina Bello","accountNumber":"AB1234",
                                 "paymentBankId":44,"paymentPassword":"123456"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(10));
        mvc.perform(post("/withdrawal-account/remove/{id}", 9)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentPassword\":\"654321\"}"))
                .andExpect(status().isOk());

        verify(accounts).create(org.mockito.ArgumentMatchers.argThat(dto ->
                "123456".equals(dto.getPaymentPassword())
                        && Long.valueOf(44L).equals(dto.getPaymentBankId())
                        && "Amina Bello".equals(dto.getAccountHolder())));
        verify(accounts).remove(
                org.mockito.ArgumentMatchers.eq(9L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        "654321".equals(dto.getPaymentPassword())));
    }

    @Test
    void mutationRejectsAnUnreadableRequestBody() throws Exception {
        mvc.perform(post("/withdrawal-account/update/{id}", 9)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void businessInvalidMutationUsesTheErrorEnvelope() throws Exception {
        when(accounts.create(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new InvalidArgumentException("Invalid account."));

        mvc.perform(post("/withdrawal-account/create")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Invalid account."));
    }
}
