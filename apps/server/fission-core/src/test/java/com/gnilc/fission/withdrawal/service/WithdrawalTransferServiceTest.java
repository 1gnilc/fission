package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentSubTransactionService;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.service.ProviderCallbackUrlFactory;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WithdrawalTransferServiceTest {
    private static final String TRANSACTION_NO =
            "PT20260831010203000000047";

    private final WithdrawalDao withdrawalDao = mock(WithdrawalDao.class);
    private final PaymentTransactionService paymentTransactionService =
            mock(PaymentTransactionService.class);
    private WithdrawalTransferService withdrawalTransferService;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        withdrawalTransferService = new WithdrawalTransferService(
                withdrawalDao,
                mock(PaymentBankService.class),
                mock(PaymentChannelService.class),
                mock(PaymentSubTransactionService.class),
                paymentTransactionService,
                mock(ProviderCallbackUrlFactory.class),
                mock(WithdrawalReleaseService.class),
                mock(WithdrawalRecordService.class),
                mock(WithdrawalRecipientChangeLogService.class),
                mock(CustomerService.class),
                Clock.fixed(
                        Instant.parse("2026-08-31T01:02:03Z"),
                        ZoneOffset.UTC),
                new I18nMessageService(source, "en-US"));
    }

    @Test
    void acceptedInitiationPersistsTheProviderAcknowledgement() {
        PaymentTransactionBo transaction = activeAttempt();
        transaction.setErrorMsg("old diagnostic");
        WithdrawalBo withdrawal = initiatingWithdrawal();
        when(paymentTransactionService.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(withdrawalDao.selectByIdForUpdate(7L)).thenReturn(withdrawal);
        when(paymentTransactionService.updateById(transaction)).thenReturn(true);
        when(withdrawalDao.transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFERRING,
                null,
                null,
                null)).thenReturn(1);

        withdrawalTransferService.recordAccepted(
                new WithdrawalTransferService.AttemptHandle(TRANSACTION_NO),
                new TransferInitiationResult("PROVIDER-47"));

        assertThat(transaction.getProviderTransactionNo())
                .isEqualTo("PROVIDER-47");
        assertThat(transaction.getErrorMsg()).isNull();
        verify(paymentTransactionService).updateById(transaction);
        verify(withdrawalDao).transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFERRING,
                null,
                null,
                null);
    }

    @Test
    void missingWithdrawalRejectsTheResultWithoutAnyWrite() {
        PaymentTransactionBo transaction = activeAttempt();
        when(paymentTransactionService.getByTransactionNo(TRANSACTION_NO, true))
                .thenReturn(transaction);
        when(withdrawalDao.selectByIdForUpdate(7L)).thenReturn(null);

        assertThatThrownBy(() -> withdrawalTransferService.recordAccepted(
                new WithdrawalTransferService.AttemptHandle(TRANSACTION_NO),
                new TransferInitiationResult("PROVIDER-47")))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Withdrawal was not found.");

        verify(paymentTransactionService, never()).updateById(transaction);
        verify(withdrawalDao, never()).transitionStatus(
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    private PaymentTransactionBo activeAttempt() {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(8L);
        transaction.setType(PaymentTransactionType.WITHDRAWAL);
        transaction.setOperation(PaymentOperation.TRANSFER);
        transaction.setRefId(7L);
        transaction.setTransactionNo(TRANSACTION_NO);
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        return transaction;
    }

    private WithdrawalBo initiatingWithdrawal() {
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setId(7L);
        withdrawal.setStatus(WithdrawalStatus.TRANSFER_INITIATING);
        return withdrawal;
    }
}
