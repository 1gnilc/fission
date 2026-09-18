package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.payment.strategy.exception.PaymentChannelStrategyContractException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationNotSentException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 隔离验证分布式锁和已识别异常编排；数据库及协议细节由替身隔离。 */
class WithdrawalTransferInitiationExecutorTest {
    private final WithdrawalTransferService transfers =
            mock(WithdrawalTransferService.class);
    private final WithdrawalTransferInitiationLock initiationLock =
            mock(WithdrawalTransferInitiationLock.class);
    private final PaymentChannelStrategy strategy =
            mock(PaymentChannelStrategy.class);
    private final RLock lock = mock(RLock.class);
    private WithdrawalTransferInitiationExecutor executor;

    @BeforeEach
    void setUp() {
        when(strategy.provider()).thenReturn(PaymentProvider.NEKPAY);
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        executor = new WithdrawalTransferInitiationExecutor(
                transfers,
                initiationLock,
                new PaymentChannelStrategyRegistry(List.of(strategy)),
                new I18nMessageService(source, "en-US"));
    }

    @Test
    void redisFailurePropagatesWithoutCallingTheProvider() throws Exception {
        WithdrawalTransferService.AttemptHandle handle = handle();
        when(transfers.resumeAttempt(7L, handle().getTransactionNo())).thenReturn(handle);
        when(initiationLock.get(handle.getTransactionNo()))
                .thenThrow(new IllegalStateException("Redis unavailable"));

        assertThatThrownBy(() -> executor.retry(7L, handle().getTransactionNo()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Redis unavailable");

        verify(strategy, never()).initiateTransfer(any());
        verify(transfers, never()).prepareInvocation(any());
    }

    @Test
    void concurrentInvocationDoesNotWaitOrCallTheProvider() throws Exception {
        WithdrawalTransferService.AttemptHandle handle = handle();
        when(transfers.resumeAttempt(7L, handle().getTransactionNo())).thenReturn(handle);
        when(initiationLock.get(handle.getTransactionNo())).thenReturn(lock);
        when(lock.tryLock()).thenReturn(false);

        assertThatThrownBy(() -> executor.retry(7L, handle().getTransactionNo()))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Transfer initiation is already in progress.");

        verify(lock).tryLock();
        verify(strategy, never()).initiateTransfer(any());
    }

    @Test
    void acquiredLockRunsTheProviderAndIsReleasedByItsOwner()
            throws Exception {
        WithdrawalTransferService.AttemptHandle handle = acquiredRetry();
        TransferInitiationResult result = new TransferInitiationResult("NP-1");
        when(strategy.initiateTransfer(null)).thenReturn(result);

        var response = executor.retry(7L, handle().getTransactionNo());

        assertThat(response.getTransactionNo()).isEqualTo(handle.getTransactionNo());
        assertThat(response.getProviderTransactionNo()).isEqualTo("NP-1");
        verify(lock).tryLock();
        verify(lock).unlock();
        verify(transfers).recordAccepted(handle, result);
    }

    @Test
    void firstNotSentRecordsTheFactAndReturnsAStableAdminError()
            throws Exception {
        WithdrawalTransferService.AttemptHandle handle = acquiredStart();
        when(strategy.initiateTransfer(null)).thenThrow(
                new PaymentInitiationNotSentException(
                        "TRANSFER_REQUEST_INVALID",
                        new IllegalArgumentException(
                                "Transfer Secret is missing")));

        assertThatThrownBy(() -> executor.initiate(7L, 9L))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The transfer request was not sent. "
                        + "Refresh to create a new transfer processing record.");

        verify(transfers).recordDefinitelyNotSent(
                handle, "Transfer Secret is missing");
        verify(lock).unlock();
    }

    @Test
    void verifiedRejectionRecordsTheFactAndReturnsAStableAdminError()
            throws Exception {
        WithdrawalTransferService.AttemptHandle handle = acquiredRetry();
        when(strategy.initiateTransfer(null)).thenThrow(
                new PaymentInitiationRejectedException(
                        "PROVIDER_REJECTED", "Insufficient balance", null));

        assertThatThrownBy(() -> executor.retry(7L, handle().getTransactionNo()))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The payment channel rejected the transfer. "
                        + "Refresh to create a new transfer processing record.");

        verify(transfers).recordRejected(handle, "Insufficient balance");
    }

    @Test
    void uncertainResultRecordsTheFactAndReturnsAStableAdminError()
            throws Exception {
        WithdrawalTransferService.AttemptHandle handle = acquiredRetry();
        when(strategy.initiateTransfer(null)).thenThrow(
                new PaymentInitiationUncertainException(
                        "INITIATION_TRANSPORT_FAILURE", null));

        assertThatThrownBy(() -> executor.retry(7L, handle().getTransactionNo()))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The transfer request may have reached the payment "
                        + "channel. Wait for a Callback, query the order, "
                        + "reconcile it, or retry the current transfer processing record.");

        verify(transfers).recordUncertain(
                handle, "INITIATION_TRANSPORT_FAILURE");
        verify(transfers, never()).recordRejected(any(), any());
    }

    /** 本轮未发送不能覆盖上轮可能已发送的事实；断言既不结束尝试，也不伪造另一种状态。 */
    @Test
    void notSentWhileRetryingIsAContractDefectWithoutStateMutation()
            throws Exception {
        acquiredRetry();
        when(strategy.initiateTransfer(null)).thenThrow(
                new PaymentInitiationNotSentException(
                        "TRANSFER_REQUEST_INVALID", null));

        assertThatThrownBy(() -> executor.retry(7L, handle().getTransactionNo()))
                .isInstanceOf(PaymentChannelStrategyContractException.class)
                .hasMessage("NotSent occurred while retrying an uncertain Attempt");

        verify(transfers, never()).recordDefinitelyNotSent(any(), any());
        verify(transfers, never()).recordUncertain(any(), any());
    }

    /** 保留同一个系统异常；不得借统一用户提示把程序失败改写为支付受理、拒绝或不确定事实。 */
    @Test
    void strategySystemFailurePropagatesWithoutPaymentStateFallback()
            throws Exception {
        acquiredRetry();
        IllegalStateException failure = new IllegalStateException(
                "Database unavailable");
        when(strategy.initiateTransfer(null)).thenThrow(failure);

        assertThatThrownBy(() -> executor.retry(7L, handle().getTransactionNo())).isSameAs(failure);

        verify(transfers, never()).recordAccepted(any(), any());
        verify(transfers, never()).recordRejected(any(), any());
        verify(transfers, never()).recordUncertain(any(), any());
    }

    private WithdrawalTransferService.AttemptHandle acquiredStart() {
        WithdrawalTransferService.AttemptHandle handle = handle();
        when(transfers.createAttempt(7L, 9L)).thenReturn(handle);
        arrangeAcquired(handle);
        return handle;
    }

    private WithdrawalTransferService.AttemptHandle acquiredRetry() {
        WithdrawalTransferService.AttemptHandle handle = handle();
        when(transfers.resumeAttempt(7L, handle().getTransactionNo())).thenReturn(handle);
        arrangeAcquired(handle);
        return handle;
    }

    /** 仅为锁与异常编排提供已选 Provider 的替身；请求为 null 不表示生产协议请求允许缺失。 */
    private void arrangeAcquired(WithdrawalTransferService.AttemptHandle handle) {
        when(initiationLock.get(handle.getTransactionNo())).thenReturn(lock);
        when(lock.tryLock()).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        when(transfers.prepareInvocation(handle)).thenReturn(
                new WithdrawalTransferService.PreparedTransfer(
                        PaymentProvider.NEKPAY, null));
    }

    private WithdrawalTransferService.AttemptHandle handle() {
        return new WithdrawalTransferService.AttemptHandle(
                "PT20260831010203000000047");
    }
}
