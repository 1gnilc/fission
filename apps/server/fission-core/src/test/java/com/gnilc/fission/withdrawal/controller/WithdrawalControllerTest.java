package com.gnilc.fission.withdrawal.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.support.ControllerTestSupport;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalConfigVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalVo;
import com.gnilc.fission.withdrawal.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WithdrawalControllerTest {
    private final WithdrawalService withdrawalService = mock(WithdrawalService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new WithdrawalController(withdrawalService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void customerConfigSubmitHistoryAndDetailStayOnCustomerRoutes() throws Exception {
        WithdrawalConfigVo config = new WithdrawalConfigVo();
        config.setFeeRate("1.00");
        WithdrawalVo withdrawal = new WithdrawalVo();
        withdrawal.setId(9L);
        when(withdrawalService.getConfig()).thenReturn(config);
        when(withdrawalService.submit(any())).thenReturn(withdrawal);
        when(withdrawalService.getPage(any()))
                .thenReturn(new PageResult<>(List.of(withdrawal), 1, 10, 1));
        when(withdrawalService.getDetail(9L)).thenReturn(withdrawal);

        mvc.perform(post("/withdrawal/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.feeRate").value("1.00"));
        mvc.perform(post("/withdrawal/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":"3000.00","paymentPassword":"123456"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(9));
        mvc.perform(post("/withdrawal/page")
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"statuses":["PENDING","APPROVED","TRANSFERRING"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].id").value(9));
        mvc.perform(post("/withdrawal/info/{id}", 9))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(9));

        verify(withdrawalService).submit(org.mockito.ArgumentMatchers.argThat(dto ->
                "3000.00".equals(dto.getAmount())
                        && "123456".equals(dto.getPaymentPassword())));
        verify(withdrawalService).getPage(org.mockito.ArgumentMatchers.argThat(dto ->
                Set.of(
                        WithdrawalStatus.PENDING,
                        WithdrawalStatus.APPROVED,
                        WithdrawalStatus.TRANSFERRING)
                        .equals(dto.getStatuses())));
    }

    @Test
    void malformedAndBusinessInvalidRequestsUseTheErrorEnvelope() throws Exception {
        mvc.perform(post("/withdrawal/submit")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        when(withdrawalService.submit(any()))
                .thenThrow(new InvalidArgumentException("Invalid withdrawal."));
        mvc.perform(post("/withdrawal/submit")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Invalid withdrawal."));
    }
}
