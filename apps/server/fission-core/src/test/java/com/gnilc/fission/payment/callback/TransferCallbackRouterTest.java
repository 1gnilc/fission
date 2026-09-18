package com.gnilc.fission.payment.callback;

import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackContext;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 验证代付回调的快照归属及路由失败出口，不依赖发起时才需要的当前通道配置。 */
class TransferCallbackRouterTest {
    private static final String TRANSACTION_NO = "PT20260814010203004000000";

    private final PaymentTransactionService transactions =
            mock(PaymentTransactionService.class);
    private final PaymentChannelStrategyRegistry strategies =
            mock(PaymentChannelStrategyRegistry.class);
    private final ProviderCallbackFailureResponder failures =
            mock(ProviderCallbackFailureResponder.class);
    private final PaymentChannelStrategy strategy =
            mock(PaymentChannelStrategy.class);
    private final TransferCallbackRouter router = new TransferCallbackRouter(
            new ProviderCallbackRouteResolver(transactions, strategies), failures);

    @Test
    void resolvesATransferSnapshotWithoutInitiationOnlyConfiguration() {
        PaymentTransactionBo transaction = transaction();
        when(transactions.getByTransactionNo(TRANSACTION_NO, false))
                .thenReturn(transaction);
        when(strategies.require(PaymentProvider.NEKPAY)).thenReturn(strategy);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        router.handle(TRANSACTION_NO, request, response);

        ArgumentCaptor<TransferCallbackContext> context =
                ArgumentCaptor.forClass(TransferCallbackContext.class);
        verify(strategy).handleTransferCallback(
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
    void rejectsAnInvalidTransactionNumberBeforeLoadingATransaction() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        router.handle("invalid", new MockHttpServletRequest(), response);

        verify(failures).write(
                PaymentOperation.TRANSFER, "invalid", 400, response);
        verify(transactions, never()).getByTransactionNo(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyBoolean());
        verify(strategies, never()).require(
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void answersATransactionResolutionFailureBeforeSelectingAStrategy() {
        when(transactions.getByTransactionNo(TRANSACTION_NO, false))
                .thenThrow(new IllegalStateException("database unavailable"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        router.handle(TRANSACTION_NO, new MockHttpServletRequest(), response);

        verify(failures).write(
                PaymentOperation.TRANSFER, TRANSACTION_NO, 500, response);
        verify(strategies, never()).require(
                org.mockito.ArgumentMatchers.any());
    }

    private PaymentTransactionBo transaction() {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(77L);
        transaction.setOperation(PaymentOperation.TRANSFER);
        transaction.setTransactionNo(TRANSACTION_NO);
        transaction.setAmount(new BigDecimal("10.00"));
        transaction.setProvider(PaymentProvider.NEKPAY);
        transaction.setMchId("merchant-1");
        transaction.setSecret("secret-1");
        transaction.setProviderTransactionNo("provider-1");
        return transaction;
    }
}
