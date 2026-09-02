package com.gnilc.fission.payment.callback;

import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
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

class CollectionCallbackRouterTest {
    private static final String TRANSACTION_NO = "PT20260814010203004000000";

    private final PaymentTransactionService paymentTransactionService =
            mock(PaymentTransactionService.class);
    private final PaymentChannelStrategyRegistry paymentChannelStrategyRegistry =
            mock(PaymentChannelStrategyRegistry.class);
    private final ProviderCallbackFailureResponder providerCallbackFailureResponder =
            mock(ProviderCallbackFailureResponder.class);
    private final PaymentChannelStrategy strategy =
            mock(PaymentChannelStrategy.class);
    private final CollectionCallbackRouter router = new CollectionCallbackRouter(
            new ProviderCallbackRouteResolver(paymentTransactionService, paymentChannelStrategyRegistry), providerCallbackFailureResponder);

    @Test
    void resolvesACollectionSnapshotWithoutInitiationOnlyConfiguration() {
        PaymentTransactionBo transaction = transaction(PaymentOperation.COLLECTION);
        when(paymentTransactionService.getByTransactionNo(TRANSACTION_NO, false))
                .thenReturn(transaction);
        when(paymentChannelStrategyRegistry.require(PaymentProvider.NEKPAY)).thenReturn(strategy);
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
        verify(providerCallbackFailureResponder, never()).write(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsATransferSnapshotAtTheCollectionRouter() {
        when(paymentTransactionService.getByTransactionNo(TRANSACTION_NO, false))
                .thenReturn(transaction(PaymentOperation.TRANSFER));
        MockHttpServletResponse response = new MockHttpServletResponse();

        router.handle(TRANSACTION_NO, new MockHttpServletRequest(), response);

        verify(providerCallbackFailureResponder).write(
                PaymentOperation.COLLECTION, TRANSACTION_NO, 404, response);
        verify(paymentChannelStrategyRegistry, never()).require(
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void answersStrategyResolutionFailureBeforeInvokingStrategy() {
        PaymentTransactionBo transaction = transaction(PaymentOperation.COLLECTION);
        when(paymentTransactionService.getByTransactionNo(TRANSACTION_NO, false))
                .thenReturn(transaction);
        when(paymentChannelStrategyRegistry.require(PaymentProvider.NEKPAY))
                .thenThrow(new IllegalArgumentException("unsupported provider"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        router.handle(TRANSACTION_NO, new MockHttpServletRequest(), response);

        verify(providerCallbackFailureResponder).write(
                PaymentOperation.COLLECTION, TRANSACTION_NO, 500, response);
        verify(strategy, never()).handleCollectionCallback(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void doesNotCatchOrRewriteAStrategyFailure() {
        PaymentTransactionBo transaction = transaction(PaymentOperation.COLLECTION);
        when(paymentTransactionService.getByTransactionNo(TRANSACTION_NO, false))
                .thenReturn(transaction);
        when(paymentChannelStrategyRegistry.require(PaymentProvider.NEKPAY)).thenReturn(strategy);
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
        verify(providerCallbackFailureResponder, never()).write(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.any());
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
