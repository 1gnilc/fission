package com.gnilc.fission.withdrawal.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.support.ControllerTestSupport;
import com.gnilc.fission.withdrawal.entity.vo.AdminWithdrawalDetailVo;
import com.gnilc.fission.withdrawal.entity.vo.AdminWithdrawalVo;
import com.gnilc.fission.withdrawal.entity.vo.TransferInitiationVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalPendingCountVo;
import com.gnilc.fission.payment.service.PaymentQueryService;
import com.gnilc.fission.withdrawal.service.WithdrawalAdministrationService;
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
    private final WithdrawalAdministrationService withdrawalAdministrationService =
            mock(WithdrawalAdministrationService.class);
    private final PaymentQueryService paymentQueryService =
            mock(PaymentQueryService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                new WithdrawalOperationController(
                        withdrawalAdministrationService, paymentQueryService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void adminReadAndStateOperationsDelegateTheirDistinctContracts() throws Exception {
        AdminWithdrawalVo row = new AdminWithdrawalVo();
        row.setId(9L);
        AdminWithdrawalDetailVo detail = new AdminWithdrawalDetailVo();
        detail.setId(9L);
        when(withdrawalAdministrationService.getPage(any()))
                .thenReturn(new PageResult<>(List.of(row), 1, 20, 1));
        when(withdrawalAdministrationService.getDetail(9L)).thenReturn(detail);
        WithdrawalPendingCountVo pendingCount = new WithdrawalPendingCountVo();
        pendingCount.setCount(5L);
        when(withdrawalAdministrationService.getPendingCount()).thenReturn(pendingCount);
        TransferInitiationVo initiation = new TransferInitiationVo();
        initiation.setTransactionNo("PT20260814010203004000000");
        initiation.setProviderTransactionNo("PROVIDER-1");
        when(withdrawalAdministrationService.initiateTransfer(
                org.mockito.ArgumentMatchers.eq(11L), any()))
                .thenReturn(initiation);

        mvc.perform(post("/withdrawal-admin/page")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].id").value(9));
        mvc.perform(post("/withdrawal-admin/info/{id}", 9))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(9));
        mvc.perform(post("/withdrawal-admin/pending-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(5));
        mvc.perform(post("/withdrawal-admin/approve/{id}", 9))
                .andExpect(status().isOk());
        mvc.perform(post("/withdrawal-admin/reject/{id}", 10)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Identity mismatch\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/withdrawal-admin/initiate-transfer/{id}", 11)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentChannelId\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.providerTransactionNo")
                        .value("PROVIDER-1"));
        mvc.perform(post("/withdrawal-admin/confirm-transfer-succeeded/{id}", 11)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Provider portal confirmed\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/withdrawal-admin/confirm-transfer-failed/{id}", 12)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Provider portal failed\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/withdrawal-admin/remark/{id}", 9)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remark\":\"Bank reference 123\"}"))
                .andExpect(status().isOk());

        verify(withdrawalAdministrationService).approve(9L);
        verify(withdrawalAdministrationService).getPendingCount();
        verify(withdrawalAdministrationService).reject(
                org.mockito.ArgumentMatchers.eq(10L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        "Identity mismatch".equals(dto.getReason())));
        verify(withdrawalAdministrationService).initiateTransfer(
                org.mockito.ArgumentMatchers.eq(11L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        Long.valueOf(3L).equals(dto.getPaymentChannelId())));
        verify(withdrawalAdministrationService).confirmTransferSucceeded(
                org.mockito.ArgumentMatchers.eq(11L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        "Provider portal confirmed".equals(dto.getReason())));
        verify(withdrawalAdministrationService).confirmTransferFailed(
                org.mockito.ArgumentMatchers.eq(12L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        "Provider portal failed".equals(dto.getReason())));
        verify(withdrawalAdministrationService).updateRemark(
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
                .when(withdrawalAdministrationService).approve(9L);
        mvc.perform(post("/withdrawal-admin/approve/{id}", 9))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Invalid withdrawal state."));
    }
}
