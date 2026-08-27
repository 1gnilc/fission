package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.exception.PaymentChannelStrategyContractException;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationNotSentException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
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

class WithdrawalTransferServiceTest {
    private final WithdrawalTransferClaimService claimService =
            mock(WithdrawalTransferClaimService.class);
    private final WithdrawalTransferResultService resultService =
            mock(WithdrawalTransferResultService.class);
    private final WithdrawalTransferInitiationLock initiationLock =
            mock(WithdrawalTransferInitiationLock.class);
    private final PaymentChannelStrategy strategy =
            mock(PaymentChannelStrategy.class);
    private final RLock lock = mock(RLock.class);
    private WithdrawalTransferService transferService;

    @BeforeEach
    void setUp() {
        when(strategy.provider()).thenReturn(PaymentProvider.NEKPAY);
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        transferService = new WithdrawalTransferService(
                claimService,
                resultService,
                initiationLock,
                new PaymentChannelStrategyRegistry(List.of(strategy)),
                new I18nMessageService(source, "en-US"));
    }

    @Test
    void redisFailurePropagatesAsASystemErrorWithoutCallingTheProvider()
            throws Exception {
        when(claimService.loadForInvocation(7L)).thenReturn(claim());
        when(initiationLock.get("PT-1"))
                .thenThrow(new IllegalStateException("Redis unavailable"));

        assertThatThrownBy(() -> transferService.retry(7L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Redis unavailable");

        verify(strategy, never()).initiateTransfer(any());
        verify(resultService, never()).recordAccepted(any(), any());
    }

    @Test
    void concurrentInvocationDoesNotWaitOrCallTheProvider()
            throws Exception {
        when(claimService.loadForInvocation(7L)).thenReturn(claim());
        when(initiationLock.get("PT-1")).thenReturn(lock);
        when(lock.tryLock()).thenReturn(false);

        assertThatThrownBy(() -> transferService.retry(7L))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Transfer initiation is already in progress.");

        verify(lock).tryLock();
        verify(strategy, never()).initiateTransfer(any());
    }

    @Test
    void acquiredLockUsesWatchdogAndIsReleasedByItsOwner() throws Exception {
        WithdrawalTransferClaim claim = claim();
        when(claimService.loadForInvocation(7L)).thenReturn(claim);
        when(initiationLock.get("PT-1")).thenReturn(lock);
        when(lock.tryLock()).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        when(strategy.initiateTransfer(null))
                .thenReturn(new TransferInitiationResult("NP-1"));
        when(resultService.recordAccepted(
                "PT-1", new TransferInitiationResult("NP-1")))
                .thenReturn(TransferInitiationApplyResult.APPLIED);

        var response = transferService.retry(7L);

        assertThat(response.getProviderTransactionNo()).isEqualTo("NP-1");
        verify(lock).tryLock();
        verify(lock).unlock();
        verify(resultService).recordAccepted(
                "PT-1", new TransferInitiationResult("NP-1"));
    }

    @Test
    void firstNotSentEndsTheAttemptAndReturnsAStableAdminError()
            throws Exception {
        WithdrawalTransferClaim claim = acquiredInvocation();
        when(claimService.create(7L, 9L)).thenReturn(claim);
        when(strategy.initiateTransfer(null)).thenThrow(
                new PaymentInitiationNotSentException(
                        "TRANSFER_REQUEST_INVALID", null));
        when(resultService.recordFailedAndRetryPending(
                "PT-1", "TRANSFER_REQUEST_INVALID"))
                .thenReturn(TransferInitiationApplyResult.APPLIED);

        assertThatThrownBy(() -> transferService.initiate(7L, 9L))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The transfer request was not sent. "
                        + "Refresh to create a new transfer processing record.");

        verify(resultService).recordFailedAndRetryPending(
                "PT-1", "TRANSFER_REQUEST_INVALID");
        verify(lock).unlock();
    }

    @Test
    void verifiedRejectionEndsTheAttemptAndReturnsAStableAdminError()
            throws Exception {
        acquiredInvocation();
        when(strategy.initiateTransfer(null)).thenThrow(
                new PaymentInitiationRejectedException(
                        "PROVIDER_REJECTED", "Insufficient balance", null));
        when(resultService.recordFailedAndRetryPending(
                "PT-1", "Insufficient balance"))
                .thenReturn(TransferInitiationApplyResult.APPLIED);

        assertThatThrownBy(() -> transferService.retry(7L))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The payment channel rejected the transfer. "
                        + "Refresh to create a new transfer processing record.");

        verify(resultService).recordFailedAndRetryPending(
                "PT-1", "Insufficient balance");
    }

    @Test
    void uncertainResultKeepsTheAttemptAndReturnsAStableAdminError()
            throws Exception {
        acquiredInvocation();
        when(strategy.initiateTransfer(null)).thenThrow(
                new PaymentInitiationUncertainException(
                        "INITIATION_TRANSPORT_FAILURE", null));
        when(resultService.recordUncertain(
                "PT-1", "INITIATION_TRANSPORT_FAILURE"))
                .thenReturn(TransferInitiationApplyResult.APPLIED);

        assertThatThrownBy(() -> transferService.retry(7L))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The transfer request may have reached the payment "
                        + "channel. Wait for a Callback, query the order, "
                        + "reconcile it, or retry the current transfer processing record.");

        verify(resultService).recordUncertain(
                "PT-1", "INITIATION_TRANSPORT_FAILURE");
        verify(resultService, never()).recordFailedAndRetryPending(any(), any());
    }

    @Test
    void notSentWhileRetryingIsAContractDefectWithoutStateMutation()
            throws Exception {
        acquiredInvocation();
        when(strategy.initiateTransfer(null)).thenThrow(
                new PaymentInitiationNotSentException(
                        "TRANSFER_REQUEST_INVALID", null));

        assertThatThrownBy(() -> transferService.retry(7L))
                .isInstanceOf(PaymentChannelStrategyContractException.class)
                .hasMessage("NotSent occurred while retrying an uncertain Attempt");

        verify(resultService, never()).recordFailedAndRetryPending(any(), any());
        verify(resultService, never()).recordUncertain(any(), any());
    }

    @Test
    void strategySystemFailurePropagatesWithoutPaymentStateFallback()
            throws Exception {
        acquiredInvocation();
        IllegalStateException failure = new IllegalStateException(
                "Database unavailable");
        when(strategy.initiateTransfer(null)).thenThrow(failure);

        assertThatThrownBy(() -> transferService.retry(7L)).isSameAs(failure);

        verify(resultService, never()).recordAccepted(any(), any());
        verify(resultService, never()).recordFailedAndRetryPending(any(), any());
        verify(resultService, never()).recordUncertain(any(), any());
    }

    private WithdrawalTransferClaim acquiredInvocation() {
        WithdrawalTransferClaim claim = claim();
        when(claimService.loadForInvocation(7L)).thenReturn(claim);
        when(initiationLock.get("PT-1")).thenReturn(lock);
        when(lock.tryLock()).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        return claim;
    }

    private WithdrawalTransferClaim claim() {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setTransactionNo("PT-1");
        transaction.setProvider(PaymentProvider.NEKPAY);
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setId(7L);
        return new WithdrawalTransferClaim(withdrawal, transaction, null);
    }
}
