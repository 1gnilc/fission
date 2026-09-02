package com.gnilc.fission.withdrawal.controller;

import com.gnilc.fission.support.ControllerTestSupport;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalAccountVo;
import com.gnilc.fission.withdrawal.service.WithdrawalAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CustomerWithdrawalAccountControllerTest {
    private final WithdrawalAccountService withdrawalAccountService = mock(WithdrawalAccountService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new CustomerWithdrawalAccountController(withdrawalAccountService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void adminCanQueryAndSaveTheCustomerAccountWithoutAPasswordField() throws Exception {
        WithdrawalAccountVo account = new WithdrawalAccountVo();
        account.setId(9L);
        account.setAccountNumber("AB1234");
        when(withdrawalAccountService.getForCustomer(7L)).thenReturn(account);
        when(withdrawalAccountService.saveForCustomer(org.mockito.ArgumentMatchers.any())).thenReturn(account);

        mvc.perform(post("/customer/withdrawal-account/{customerId}", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountNumber").value("AB1234"));
        mvc.perform(post("/customer/withdrawal-account/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":7,"accountHolder":"Amina Bello",
                                 "accountNumber":"AB1234","paymentBankId":44}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(9));

        verify(withdrawalAccountService).saveForCustomer(org.mockito.ArgumentMatchers.argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())
                        && Long.valueOf(44L).equals(dto.getPaymentBankId())));
    }
}
