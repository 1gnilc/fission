package com.gnilc.novum.deposit.controller;

import com.gnilc.novum.common.ip2.Ip2LocationService;
import com.gnilc.novum.deposit.callback.PaymentCallbackHandler;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.deposit.entity.enums.PaymentCallbackResult;
import com.gnilc.novum.deposit.service.PaymentCallbackLogService;
import com.gnilc.novum.deposit.service.PaymentTransactionService;
import com.gnilc.novum.deposit.strategy.DepositChannelStrategy;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentCallbackControllerTest {
    private static final String TXN_ID = "PT20260814010203004000000";

    private final PaymentTransactionService transactions = mock(PaymentTransactionService.class);
    private final PaymentCallbackLogService callbackLogs = mock(PaymentCallbackLogService.class);
    private final DepositChannelStrategy first = mock(DepositChannelStrategy.class);
    private final DepositChannelStrategy second = mock(DepositChannelStrategy.class);
    private final Ip2LocationService ip2Location = mock(Ip2LocationService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        when(ip2Location.getRequestIp()).thenReturn("203.0.113.9");
        PaymentCallbackHandler handler = new PaymentCallbackHandler(
                transactions,
                callbackLogs,
                List.of(first, second),
                ip2Location,
                Clock.fixed(Instant.parse("2026-08-14T05:00:00Z"), ZoneOffset.UTC));
        mvc = MockMvcBuilders.standaloneSetup(
                new PaymentCallbackController(handler)).build();
    }

    @Test
    void invalidTransactionIdReturnsPlainBadRequestWithoutDatabaseAccess() throws Exception {
        mvc.perform(post("/payment/callback/not-a-txn").content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("bad request"));

        verify(transactions, never()).getByTxnId(any(), any(Boolean.class));
        verify(callbackLogs, never()).appendIndependent(any());
    }

    @Test
    void unknownValidTransactionReturnsPlainNotFoundWithoutCallbackLog() throws Exception {
        when(transactions.getByTxnId(TXN_ID, false)).thenReturn(null);

        mvc.perform(post("/payment/callback/{txnId}", TXN_ID).content("{}"))
                .andExpect(status().isNotFound())
                .andExpect(content().string("not found"));

        verify(callbackLogs, never()).appendIndependent(any());
    }

    @Test
    void oversizedKnownCallbackIsLoggedAndSkipsEveryStrategy() throws Exception {
        when(transactions.getByTxnId(TXN_ID, false)).thenReturn(transaction());
        when(callbackLogs.appendIndependent(any())).thenReturn(true);

        mvc.perform(post("/payment/callback/{txnId}", TXN_ID)
                        .content(new byte[64 * 1024 + 1]))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(content().string("payload too large"));

        verify(callbackLogs).appendIndependent(org.mockito.ArgumentMatchers.argThat(log ->
                log.getResult() == PaymentCallbackResult.REJECTED
                        && "BODY_TOO_LARGE".equals(log.getMessage())
                        && log.getHttpStatus() == 413
                        && Boolean.TRUE.equals(log.getTruncated())
                        && log.getRawBody().length() == 64 * 1024));
        verify(first, never()).supportsCallback(any());
        verify(second, never()).supportsCallback(any());
    }

    @Test
    void exactlyOneMatchingStrategyReceivesTheSameRepeatableRequest() throws Exception {
        when(transactions.getByTxnId(TXN_ID, false)).thenReturn(transaction());
        when(first.supportsCallback(any())).thenReturn(false);
        when(second.supportsCallback(any())).thenReturn(true);
        doAnswer(invocation -> {
            HttpServletResponse response = invocation.getArgument(1);
            response.setStatus(202);
            response.getWriter().write("provider response");
            return null;
        }).when(second).callback(any(), any());

        mvc.perform(post("/payment/callback/{txnId}", TXN_ID)
                        .contentType("application/json")
                        .content("{\"txnId\":\"" + TXN_ID + "\"}"))
                .andExpect(status().isAccepted())
                .andExpect(content().string("provider response"));

        verify(first).supportsCallback(any());
        verify(second).supportsCallback(any());
        verify(second).callback(any(), any());
    }

    private PaymentTransactionBo transaction() {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(7L);
        transaction.setTxnId(TXN_ID);
        return transaction;
    }
}
