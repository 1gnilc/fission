package com.gnilc.novum.deposit.strategy;

import com.gnilc.novum.common.ip2.Ip2LocationService;
import com.gnilc.novum.deposit.callback.CallbackWrapper;
import com.gnilc.novum.deposit.config.PaymentProperties;
import com.gnilc.novum.deposit.entity.bo.PaymentCallbackLogBo;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.deposit.entity.enums.DepositCompletionSource;
import com.gnilc.novum.deposit.entity.enums.PaymentCallbackResult;
import com.gnilc.novum.deposit.service.DepositCompletionResult;
import com.gnilc.novum.deposit.service.DepositCompletionService;
import com.gnilc.novum.deposit.service.PaymentCallbackLogService;
import com.gnilc.novum.deposit.service.PaymentTransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MockDepositCallbackTest {
    private static final String TXN_ID = "PT20260814010203004000000";
    private static final String SECRET = "provider-secret";

    private final PaymentTransactionService transactions = mock(PaymentTransactionService.class);
    private final DepositCompletionService completion = mock(DepositCompletionService.class);
    private final PaymentCallbackLogService callbackLogs = mock(PaymentCallbackLogService.class);
    private final Ip2LocationService ip2Location = mock(Ip2LocationService.class);
    private MockDepositChannelStrategy strategy;

    @BeforeEach
    void setUp() {
        when(ip2Location.getRequestIp()).thenReturn("203.0.113.9");
        strategy = new MockDepositChannelStrategy(
                new PaymentProperties(),
                transactions,
                completion,
                callbackLogs,
                ip2Location,
                Clock.fixed(Instant.parse("2026-08-14T05:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void validCallbackUsesExactRawBodyForAuthenticationAndCompletion() throws Exception {
        String body = "{\"txnId\":\"" + TXN_ID
                + "\",\"amount\":\"3000.00\",\"status\":\"SUCCESS\"}";
        PaymentTransactionBo transaction = transaction();
        when(transactions.getByTxnId(TXN_ID, false)).thenReturn(transaction);
        when(completion.complete(any())).thenReturn(new DepositCompletionResult(
                TXN_ID,
                new java.math.BigDecimal("3200.00"),
                DepositCompletionSource.PROVIDER,
                Instant.parse("2026-08-14T05:00:00Z"),
                false));
        MockHttpServletRequest request = request(body, signature(body));
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.callback(new CallbackWrapper(request), response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).isEqualTo("success");
        verify(completion).complete(org.mockito.ArgumentMatchers.argThat(command ->
                command.source() == DepositCompletionSource.PROVIDER
                        && command.amount().toPlainString().equals("3000.00")
                        && command.callbackLog() != null
                        && command.callbackLog().getRawBody().equals(body)));
        verify(callbackLogs, never()).appendIndependent(any());
    }

    @Test
    void invalidSignatureIsLoggedAndDoesNotComplete() throws Exception {
        String body = "{\"txnId\":\"" + TXN_ID
                + "\",\"amount\":\"3000.00\",\"status\":\"SUCCESS\"}";
        when(transactions.getByTxnId(TXN_ID, false)).thenReturn(transaction());
        when(callbackLogs.appendIndependent(any())).thenReturn(true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.callback(new CallbackWrapper(request(body, "0".repeat(64))), response);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).isEqualTo("unauthorized");
        verify(callbackLogs).appendIndependent(
                org.mockito.ArgumentMatchers.argThat(log ->
                        log.getResult() == PaymentCallbackResult.REJECTED
                                && "INVALID_SIGNATURE".equals(log.getMessage())
                                && log.getHttpStatus() == 401));
        verify(completion, never()).complete(any());
    }

    @Test
    void malformedBodyForKnownTransactionIsLoggedAndDoesNotComplete() throws Exception {
        String body = "{malformed";
        when(transactions.getByTxnId(TXN_ID, false)).thenReturn(transaction());
        when(callbackLogs.appendIndependent(any())).thenReturn(true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.callback(new CallbackWrapper(request(body, "0".repeat(64))), response);

        assertThat(response.getStatus()).isEqualTo(400);
        verify(callbackLogs).appendIndependent(
                org.mockito.ArgumentMatchers.argThat(log ->
                        log.getResult() == PaymentCallbackResult.REJECTED
                                && "INVALID_BODY".equals(log.getMessage())
                                && log.getRawBody().equals(body)
                                && log.getHttpStatus() == 400));
        verify(completion, never()).complete(any());
    }

    private MockHttpServletRequest request(String body, String signature) {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "POST", "/payment/callback/" + TXN_ID);
        request.setRequestURI("/payment/callback/" + TXN_ID);
        request.setContentType("application/json");
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        request.addHeader("X-Mock-Signature", signature);
        request.setRemoteAddr("203.0.113.9");
        return request;
    }

    private PaymentTransactionBo transaction() {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(7L);
        transaction.setTxnId(TXN_ID);
        transaction.setCode("MOCK");
        transaction.setGateway("https://provider.test/initiate");
        transaction.setSecret(SECRET);
        return transaction;
    }

    private String signature(String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
    }
}
