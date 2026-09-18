package com.gnilc.fission.payment.callback;

import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import ch.qos.logback.classic.Level;
import com.gnilc.fission.payment.PaymentLogCapture;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackContext;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 验证代收回调只依赖交易快照路由，委派后不抢占 Provider 协议的响应处理。 */
class CollectionCallbackRouterTest {
    private static final String TRANSACTION_NO = "PT20260814010203004000000";

    private final PaymentTransactionService transactions =
            mock(PaymentTransactionService.class);
    private final PaymentChannelStrategyRegistry strategies =
            mock(PaymentChannelStrategyRegistry.class);
    private final ProviderCallbackFailureResponder failures =
            mock(ProviderCallbackFailureResponder.class);
    private final PaymentChannelStrategy strategy =
            mock(PaymentChannelStrategy.class);
    private final CollectionCallbackRouter router = new CollectionCallbackRouter(
            new ProviderCallbackRouteResolver(transactions, strategies), failures);

    @Test
    void resolvesACollectionSnapshotWithoutInitiationOnlyConfiguration() {
        PaymentTransactionBo transaction = transaction(PaymentOperation.COLLECTION);
        when(transactions.getByTransactionNo(TRANSACTION_NO, false))
                .thenReturn(transaction);
        when(strategies.require(PaymentProvider.NEKPAY)).thenReturn(strategy);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        router.handle(TRANSACTION_NO, request, response);

        ArgumentCaptor<CollectionCallbackContext> context =
                ArgumentCaptor.forClass(CollectionCallbackContext.class);
        verify(strategy).handleCollectionCallback(
                context.capture(), org.mockito.ArgumentMatchers.same(request),
                org.mockito.ArgumentMatchers.same(response));
        assertThat(context.getValue().getPaymentTransactionId()).isEqualTo(77L);
        assertThat(context.getValue().getTransactionNo()).isEqualTo(TRANSACTION_NO);
        assertThat(context.getValue().getAmount()).isEqualByComparingTo("10.00");
        assertThat(context.getValue().getProviderTransactionNo())
                .isEqualTo("provider-1");
        assertThat(context.getValue().getConfig().getMchId()).isEqualTo("merchant-1");
        assertThat(context.getValue().getConfig().getSecret()).isEqualTo("secret-1");
        verify(failures, never()).write(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsATransferSnapshotAtTheCollectionRouter() {
        when(transactions.getByTransactionNo(TRANSACTION_NO, false))
                .thenReturn(transaction(PaymentOperation.TRANSFER));
        MockHttpServletResponse response = new MockHttpServletResponse();

        router.handle(TRANSACTION_NO, new MockHttpServletRequest(), response);

        verify(failures).write(
                PaymentOperation.COLLECTION, TRANSACTION_NO, 404, response);
        verify(strategies, never()).require(
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void answersStrategyResolutionFailureBeforeInvokingStrategy() {
        PaymentTransactionBo transaction = transaction(PaymentOperation.COLLECTION);
        when(transactions.getByTransactionNo(TRANSACTION_NO, false))
                .thenReturn(transaction);
        when(strategies.require(PaymentProvider.NEKPAY))
                .thenThrow(new IllegalArgumentException("unsupported provider"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        router.handle(TRANSACTION_NO, new MockHttpServletRequest(), response);

        verify(failures).write(
                PaymentOperation.COLLECTION, TRANSACTION_NO, 500, response);
        verify(strategy, never()).handleCollectionCallback(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void doesNotCatchOrRewriteAStrategyFailure() {
        PaymentTransactionBo transaction = transaction(PaymentOperation.COLLECTION);
        when(transactions.getByTransactionNo(TRANSACTION_NO, false))
                .thenReturn(transaction);
        when(strategies.require(PaymentProvider.NEKPAY)).thenReturn(strategy);
        RuntimeException failure = new IllegalStateException("strategy failure");
        doThrow(failure).when(strategy).handleCollectionCallback(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(HttpServletRequest.class),
                org.mockito.ArgumentMatchers.any());

        assertThatThrownBy(() -> router.handle(
                TRANSACTION_NO,
                new MockHttpServletRequest(),
                new MockHttpServletResponse()))
                .isSameAs(failure);
        verify(failures, never()).write(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"TRANSACTION_NOT_FOUND", "TRANSACTION_ID_MISSING", "OPERATION_MISMATCH",
            "SNAPSHOT_PROVIDER_MISSING", "SNAPSHOT_AMOUNT_MISSING", "TRANSACTION_NUMBER_MISMATCH",
            "SNAPSHOT_MCH_ID_MISSING", "SNAPSHOT_SECRET_MISSING"})
    void routingRejectionsExplainTheMissingOrMismatchedSnapshotFact(String reason) {
        PaymentTransactionBo transaction = transaction(PaymentOperation.COLLECTION);
        switch (reason) {
            case "TRANSACTION_ID_MISSING" -> transaction.setId(null);
            case "OPERATION_MISMATCH" -> transaction.setOperation(PaymentOperation.TRANSFER);
            case "SNAPSHOT_PROVIDER_MISSING" -> transaction.setProvider(null);
            case "SNAPSHOT_AMOUNT_MISSING" -> transaction.setAmount(null);
            case "TRANSACTION_NUMBER_MISMATCH" -> transaction.setTransactionNo("PT-other");
            case "SNAPSHOT_MCH_ID_MISSING" -> transaction.setMchId(null);
            case "SNAPSHOT_SECRET_MISSING" -> transaction.setSecret(null);
        }
        when(transactions.getByTransactionNo(TRANSACTION_NO, false))
                .thenReturn(reason.equals("TRANSACTION_NOT_FOUND") ? null : transaction);
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            router.handle(TRANSACTION_NO, new MockHttpServletRequest(), response);
            assertThat(capture.messages(Level.WARN)).singleElement().asString()
                    .contains("reason=" + reason, "httpStatus=404", "transactionNo=" + TRANSACTION_NO)
                    .doesNotContain("secret-1", "merchant-1");
        }
        verify(failures).write(PaymentOperation.COLLECTION, TRANSACTION_NO, 404, response);
        verify(strategies, never()).require(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void lookupFailureIncludesSanitizedCauseAndPhase() {
        when(transactions.getByTransactionNo(TRANSACTION_NO, false)).thenThrow(
                new IllegalStateException("lookup failed", new IllegalArgumentException("secret=hidden-secret")));
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            router.handle(TRANSACTION_NO, new MockHttpServletRequest(), new MockHttpServletResponse());
            assertThat(capture.messages(Level.ERROR)).singleElement().asString()
                    .contains("phase=TRANSACTION_LOOKUP", "lookup failed", "Caused by:")
                    .doesNotContain("hidden-secret");
        }
    }

    @Test
    void malformedRouteReferenceCannotInjectLogLines() {
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            router.handle("PT\nsecret=hidden-secret", new MockHttpServletRequest(), new MockHttpServletResponse());
            assertThat(capture.messages()).contains("transactionNo=invalid", "reason=TRANSACTION_NUMBER_INVALID")
                    .doesNotContain("hidden-secret");
        }
    }

    private PaymentTransactionBo transaction(PaymentOperation operation) {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(77L);
        transaction.setOperation(operation);
        transaction.setTransactionNo(TRANSACTION_NO);
        transaction.setAmount(new BigDecimal("10.00"));
        transaction.setProvider(PaymentProvider.NEKPAY);
        transaction.setMchId("merchant-1");
        transaction.setSecret("secret-1");
        transaction.setProviderTransactionNo("provider-1");
        return transaction;
    }
}
