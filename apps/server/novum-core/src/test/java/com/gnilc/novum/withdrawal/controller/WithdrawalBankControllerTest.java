package com.gnilc.novum.withdrawal.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.novum.support.ControllerTestSupport;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalBankVo;
import com.gnilc.novum.withdrawal.service.WithdrawalBankService;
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

class WithdrawalBankControllerTest {
    private final WithdrawalBankService banks = mock(WithdrawalBankService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new WithdrawalBankController(banks))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void adminAndCustomerCatalogRoutesKeepTheirSeparateFilters() throws Exception {
        WithdrawalBankVo bank = new WithdrawalBankVo();
        bank.setId(9L);
        bank.setCode("opaque-044");
        bank.setName("First Bank");
        bank.setStatus(true);
        when(banks.getList(false)).thenReturn(List.of(bank));
        when(banks.getList(true)).thenReturn(List.of(bank));
        when(banks.create(org.mockito.ArgumentMatchers.any())).thenReturn(10L);

        mvc.perform(post("/withdrawal-bank/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].code").value("opaque-044"));
        mvc.perform(post("/withdrawal-bank/enabled"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value(true));
        mvc.perform(post("/withdrawal-bank/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Second Bank","code":"opaque-050","status":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(10));

        verify(banks).getList(false);
        verify(banks).getList(true);
        verify(banks).create(org.mockito.ArgumentMatchers.argThat(dto ->
                "Second Bank".equals(dto.getName())
                        && "opaque-050".equals(dto.getCode())));
    }

    @Test
    void createRejectsAnUnreadableRequestBody() throws Exception {
        mvc.perform(post("/withdrawal-bank/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void businessInvalidCreateUsesTheErrorEnvelope() throws Exception {
        when(banks.create(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new InvalidArgumentException("Invalid bank."));

        mvc.perform(post("/withdrawal-bank/create")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Invalid bank."));
    }
}
