package com.gnilc.fission.withdrawal.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.service.PaymentQueryService;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import com.gnilc.fission.withdrawal.entity.vo.TransferInitiationVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalConfigVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalDetailVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalPendingCountVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalSummaryVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalVo;
import com.gnilc.fission.withdrawal.service.WithdrawalService;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WithdrawalControllerTest {
    private final WithdrawalService withdrawals = mock(WithdrawalService.class);
    private MockMvc mvc;
    private final PaymentQueryService paymentQueryService =
            mock(PaymentQueryService.class);

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new WithdrawalController(withdrawals, paymentQueryService)).build();
    }

    @Test
    void customerConfigSubmitHistoryAndDetailStayOnCustomerRoutes() throws Exception {
        WithdrawalConfigVo config = new WithdrawalConfigVo();
        config.setFeeRate(new java.math.BigDecimal("1.00"));
        WithdrawalSummaryVo withdrawal = new WithdrawalSummaryVo();
        withdrawal.setId(9L);
        when(withdrawals.getConfig()).thenReturn(config);
        when(withdrawals.submit(any())).thenReturn(withdrawal);
        when(withdrawals.getSummaryPage(any()))
                .thenReturn(new PageResult<>(List.of(withdrawal), 1, 10, 1));
        when(withdrawals.getSummary(9L)).thenReturn(withdrawal);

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

        verify(withdrawals).submit(org.mockito.ArgumentMatchers.argThat(dto ->
                "3000.00".equals(dto.getAmount())
                        && "123456".equals(dto.getPaymentPassword())));
        verify(withdrawals).getSummaryPage(org.mockito.ArgumentMatchers.argThat(dto ->
                Set.of(
                        WithdrawalStatus.PENDING,
                        WithdrawalStatus.APPROVED,
                        WithdrawalStatus.TRANSFERRING)
                        .equals(dto.getStatuses())));
    }

    @Test
    void readAndStateOperationsDelegateTheirDistinctContracts() throws Exception {
        WithdrawalVo row = new WithdrawalVo();
        row.setId(9L);
        WithdrawalDetailVo detail = new WithdrawalDetailVo();
        detail.setId(9L);
        when(withdrawals.getPage(any()))
                .thenReturn(new PageResult<>(List.of(row), 1, 20, 1));
        when(withdrawals.getDetail(9L)).thenReturn(detail);
        WithdrawalPendingCountVo pendingCount = new WithdrawalPendingCountVo();
        pendingCount.setCount(5L);
        when(withdrawals.getPendingCount()).thenReturn(pendingCount);
        TransferInitiationVo initiation = new TransferInitiationVo();
        initiation.setTransactionNo("PT20260814010203004000000");
        initiation.setProviderTransactionNo("PROVIDER-1");
        when(withdrawals.initiateTransfer(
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

        verify(withdrawals).approve(9L);
        verify(withdrawals).getPendingCount();
        verify(withdrawals).reject(
                org.mockito.ArgumentMatchers.eq(10L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        "Identity mismatch".equals(dto.getReason())));
        verify(withdrawals).initiateTransfer(
                org.mockito.ArgumentMatchers.eq(11L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        Long.valueOf(3L).equals(dto.getPaymentChannelId())));
        verify(withdrawals).confirmTransferSucceeded(
                org.mockito.ArgumentMatchers.eq(11L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        "Provider portal confirmed".equals(dto.getReason())));
        verify(withdrawals).confirmTransferFailed(
                org.mockito.ArgumentMatchers.eq(12L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        "Provider portal failed".equals(dto.getReason())));
        verify(withdrawals).updateRemark(
                org.mockito.ArgumentMatchers.eq(9L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        "Bank reference 123".equals(dto.getRemark())));
    }
}
