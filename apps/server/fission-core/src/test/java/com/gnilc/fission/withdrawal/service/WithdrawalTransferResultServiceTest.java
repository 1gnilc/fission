package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WithdrawalTransferResultServiceTest {
    @Test
    void acceptedResultBindsTheProviderNumberAndMovesToTransferring() {
        Fixture fixture = fixture(
                WithdrawalStatus.TRANSFER_INITIATING,
                PaymentTransactionStatus.IN_PROGRESS);
        fixture.transaction.setErrorMsg("old diagnostic");
        when(fixture.withdrawalDao.transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFERRING,
                null,
                null,
                null)).thenReturn(1);

        TransferInitiationApplyResult result = fixture.service.recordAccepted(
                "PT-1", new TransferInitiationResult("PROVIDER-1"));

        assertThat(result).isEqualTo(TransferInitiationApplyResult.APPLIED);
        assertThat(fixture.transaction.getProviderTransactionNo())
                .isEqualTo("PROVIDER-1");
        assertThat(fixture.transaction.getErrorMsg()).isNull();
        InOrder lockOrder = inOrder(
                fixture.paymentTransactionService, fixture.withdrawalDao);
        lockOrder.verify(fixture.paymentTransactionService)
                .getByTransactionNo("PT-1", true);
        lockOrder.verify(fixture.withdrawalDao).selectByIdForUpdate(7L);
        verify(fixture.paymentTransactionService)
                .updateById(fixture.transaction);
        verify(fixture.withdrawalDao).transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFERRING,
                null,
                null,
                null);
    }

    @Test
    void rejectedResultEndsTheAttemptAndMovesToRetryPending() {
        Fixture fixture = fixture(
                WithdrawalStatus.TRANSFER_INITIATING,
                PaymentTransactionStatus.IN_PROGRESS);
        when(fixture.withdrawalDao.transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFER_RETRY_PENDING,
                null,
                null,
                null)).thenReturn(1);

        TransferInitiationApplyResult result = fixture.service
                .recordFailedAndRetryPending("PT-1", "Provider rejected");

        assertThat(result).isEqualTo(TransferInitiationApplyResult.APPLIED);
        assertThat(fixture.transaction.getStatus())
                .isEqualTo(PaymentTransactionStatus.FAILED);
        assertThat(fixture.transaction.getErrorMsg())
                .isEqualTo("Provider rejected");
        verify(fixture.withdrawalDao).transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFER_RETRY_PENDING,
                null,
                null,
                null);
    }

    @Test
    void aCallbackCompletedStateIsNotOverwrittenByTheSyncResult() {
        Fixture fixture = fixture(
                WithdrawalStatus.PAID,
                PaymentTransactionStatus.COMPLETED);

        TransferInitiationApplyResult result = fixture.service.recordAccepted(
                "PT-1", new TransferInitiationResult("PROVIDER-1"));

        assertThat(result)
                .isEqualTo(TransferInitiationApplyResult.STATE_CHANGED);
        verify(fixture.paymentTransactionService, never()).updateById(
                fixture.transaction);
        verify(fixture.withdrawalDao, never()).transitionStatus(
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                isNull(),
                isNull(),
                isNull());
    }

    @Test
    void uncertainResultStoresTheSanitizedErrorOnTheActiveAttempt() {
        WithdrawalDao withdrawalDao = mock(WithdrawalDao.class);
        PaymentTransactionService paymentTransactionService =
                mock(PaymentTransactionService.class);
        I18nMessageService i18nMessageService = mock(I18nMessageService.class);
        when(i18nMessageService.get(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(8L);
        transaction.setType(PaymentTransactionType.WITHDRAWAL);
        transaction.setOperation(PaymentOperation.TRANSFER);
        transaction.setRefId(7L);
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setId(7L);
        withdrawal.setStatus(WithdrawalStatus.TRANSFER_INITIATING);
        when(paymentTransactionService.getByTransactionNo("PT-1", false))
                .thenReturn(transaction);
        when(paymentTransactionService.getByTransactionNo("PT-1", true))
                .thenReturn(transaction);
        when(paymentTransactionService.getTransferHistory(7L))
                .thenReturn(List.of(transaction));
        when(withdrawalDao.selectByIdForUpdate(7L)).thenReturn(withdrawal);
        when(paymentTransactionService.updateById(transaction)).thenReturn(true);
        WithdrawalTransferResultService service =
                new WithdrawalTransferResultService(
                        withdrawalDao,
                        paymentTransactionService,
                        i18nMessageService);

        TransferInitiationApplyResult result = service.recordUncertain(
                "PT-1",
                "account=1234567890 secret=merchant-secret sign=callback-signature");

        assertThat(result).isEqualTo(TransferInitiationApplyResult.APPLIED);

        ArgumentCaptor<PaymentTransactionBo> saved =
                ArgumentCaptor.forClass(PaymentTransactionBo.class);
        verify(paymentTransactionService).updateById(saved.capture());
        assertThat(saved.getValue().getErrorMsg())
                .contains("account=[REDACTED]")
                .contains("secret=[REDACTED]")
                .contains("sign=[REDACTED]")
                .doesNotContain("1234567890")
                .doesNotContain("merchant-secret")
                .doesNotContain("callback-signature");
    }

    private Fixture fixture(
            WithdrawalStatus withdrawalStatus,
            PaymentTransactionStatus transactionStatus) {
        WithdrawalDao withdrawalDao = mock(WithdrawalDao.class);
        PaymentTransactionService paymentTransactionService =
                mock(PaymentTransactionService.class);
        I18nMessageService i18nMessageService = mock(I18nMessageService.class);
        when(i18nMessageService.get(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(8L);
        transaction.setType(PaymentTransactionType.WITHDRAWAL);
        transaction.setOperation(PaymentOperation.TRANSFER);
        transaction.setRefId(7L);
        transaction.setStatus(transactionStatus);
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setId(7L);
        withdrawal.setStatus(withdrawalStatus);
        when(paymentTransactionService.getByTransactionNo("PT-1", false))
                .thenReturn(transaction);
        when(paymentTransactionService.getByTransactionNo("PT-1", true))
                .thenReturn(transaction);
        when(paymentTransactionService.getTransferHistory(7L))
                .thenReturn(List.of(transaction));
        when(withdrawalDao.selectByIdForUpdate(7L)).thenReturn(withdrawal);
        when(paymentTransactionService.updateById(transaction)).thenReturn(true);
        return new Fixture(
                withdrawalDao,
                paymentTransactionService,
                transaction,
                new WithdrawalTransferResultService(
                        withdrawalDao,
                        paymentTransactionService,
                        i18nMessageService));
    }

    private static final class Fixture {
        private final WithdrawalDao withdrawalDao;
        private final PaymentTransactionService paymentTransactionService;
        private final PaymentTransactionBo transaction;
        private final WithdrawalTransferResultService service;

        private Fixture(
                WithdrawalDao withdrawalDao,
                PaymentTransactionService paymentTransactionService,
                PaymentTransactionBo transaction,
                WithdrawalTransferResultService service) {
            this.withdrawalDao = withdrawalDao;
            this.paymentTransactionService = paymentTransactionService;
            this.transaction = transaction;
            this.service = service;
        }
    }
}
