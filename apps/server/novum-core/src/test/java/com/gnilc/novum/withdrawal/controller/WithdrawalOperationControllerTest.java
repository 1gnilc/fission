package com.gnilc.novum.withdrawal.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.support.ControllerTestSupport;
import com.gnilc.novum.withdrawal.entity.vo.AdminWithdrawalDetailVo;
import com.gnilc.novum.withdrawal.entity.vo.AdminWithdrawalVo;
import com.gnilc.novum.withdrawal.service.WithdrawalAdministrationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WithdrawalOperationControllerTest {
    private final WithdrawalAdministrationService operations =
            mock(WithdrawalAdministrationService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                new WithdrawalOperationController(operations))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void adminReadAndStateOperationsDelegateTheirDistinctContracts() throws Exception {
        AdminWithdrawalVo row = new AdminWithdrawalVo();
        row.setId(9L);
        AdminWithdrawalDetailVo detail = new AdminWithdrawalDetailVo();
        detail.setId(9L);
        when(operations.getPage(any()))
                .thenReturn(new PageResult<>(List.of(row), 1, 20, 1));
        when(operations.getDetail(9L)).thenReturn(detail);

        mvc.perform(post("/withdrawal-admin/page")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].id").value(9));
        mvc.perform(post("/withdrawal-admin/info/{id}", 9))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(9));
        mvc.perform(post("/withdrawal-admin/approve/{id}", 9))
                .andExpect(status().isOk());
        mvc.perform(post("/withdrawal-admin/reject/{id}", 10)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Identity mismatch\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/withdrawal-admin/paid/{id}", 11))
                .andExpect(status().isOk());
        mvc.perform(post("/withdrawal-admin/paid/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[11,12]}"))
                .andExpect(status().isOk());
        mvc.perform(post("/withdrawal-admin/remark/{id}", 9)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remark\":\"Bank reference 123\"}"))
                .andExpect(status().isOk());

        verify(operations).approve(9L);
        verify(operations).reject(
                org.mockito.ArgumentMatchers.eq(10L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        "Identity mismatch".equals(dto.getReason())));
        verify(operations).markPaid(11L);
        verify(operations).markBatchPaid(
                org.mockito.ArgumentMatchers.argThat(dto ->
                        dto.getIds().equals(List.of(11L, 12L))));
        verify(operations).updateRemark(
                org.mockito.ArgumentMatchers.eq(9L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        "Bank reference 123".equals(dto.getRemark())));
    }

    @Test
    void malformedAndBusinessInvalidRequestsUseTheErrorEnvelope() throws Exception {
        mvc.perform(post("/withdrawal-admin/reject/{id}", 9)
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        doThrow(new InvalidArgumentException("Invalid withdrawal state."))
                .when(operations).approve(9L);
        mvc.perform(post("/withdrawal-admin/approve/{id}", 9))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Invalid withdrawal state."));
    }
}
