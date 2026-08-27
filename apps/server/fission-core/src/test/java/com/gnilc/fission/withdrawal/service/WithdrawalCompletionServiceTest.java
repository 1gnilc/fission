package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WithdrawalCompletionServiceTest {
    private static final Instant COMPLETED_AT =
            Instant.parse("2026-08-19T00:00:00Z");

    private final WithdrawalDao withdrawalDao = mock(WithdrawalDao.class);
    private final PaymentTransactionService paymentTransactionService =
            mock(PaymentTransactionService.class);
    private final CustomerService customerService = mock(CustomerService.class);
    private WithdrawalCompletionService completionService;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        completionService = new WithdrawalCompletionService(
                withdrawalDao,
                paymentTransactionService,
                customerService,
                Clock.fixed(COMPLETED_AT, ZoneOffset.UTC),
                new I18nMessageService(source, "en-US"));
    }

    @Test
    void conclusiveFailureEndsTheAttemptButKeepsTheWithdrawalRetryable() {
        PaymentTransactionBo transaction = activeAttempt(8L, "PT-1");
        WithdrawalBo withdrawal = activeWithdrawal();
        arrangeCallback(transaction, withdrawal);
        when(withdrawalDao.transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFER_RETRY_PENDING,
                null,
                null,
                null)).thenReturn(1);
        when(paymentTransactionService.updateById(transaction)).thenReturn(true);

        PaymentSubTransactionStatus result = completionService.apply(
                providerTransfer(
                        "PT-1", "NP-1", PaymentSubTransactionOutcome.FAILED));

        assertThat(result).isEqualTo(PaymentSubTransactionStatus.APPLIED);
        assertThat(transaction.getStatus())
                .isEqualTo(PaymentTransactionStatus.FAILED);
        assertThat(transaction.getCompletionSource())
                .isEqualTo(PaymentCompletionSource.PROVIDER);
        assertThat(transaction.getCompletionTime()).isEqualTo(COMPLETED_AT);
        assertThat(transaction.getProviderTransactionNo()).isEqualTo("NP-1");
        verify(customerService, never()).increaseWithdrawTotal(
                withdrawal.getCustomerId(), withdrawal.getAmount());
    }

    @Test
    void verifiedSuccessCanCompleteAnInitiatingAttempt() {
        PaymentTransactionBo transaction = activeAttempt(8L, "PT-1");
        WithdrawalBo withdrawal = activeWithdrawal();
        arrangeCallback(transaction, withdrawal);
        when(withdrawalDao.transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.PAID,
                null,
                COMPLETED_AT,
                null)).thenReturn(1);
        when(customerService.increaseWithdrawTotal(
                withdrawal.getCustomerId(), withdrawal.getAmount()))
                .thenReturn(true);
        when(paymentTransactionService.updateById(transaction)).thenReturn(true);

        assertThat(completionService.apply(providerTransfer(
                "PT-1", "NP-1", PaymentSubTransactionOutcome.SUCCEEDED)))
                .isEqualTo(PaymentSubTransactionStatus.APPLIED);
        assertThat(transaction.getStatus())
                .isEqualTo(PaymentTransactionStatus.COMPLETED);
        InOrder lockOrder = inOrder(paymentTransactionService, withdrawalDao);
        lockOrder.verify(paymentTransactionService)
                .getByTransactionNo("PT-1", true);
        lockOrder.verify(withdrawalDao).selectByIdForUpdate(7L);
    }

    @Test
    void finalAttemptWithoutASubTransactionConflicts() {
        PaymentTransactionBo old = activeAttempt(8L, "PT-OLD");
        old.setStatus(PaymentTransactionStatus.FAILED);
        old.setProviderTransactionNo("NP-OLD");
        PaymentTransactionBo current = activeAttempt(9L, "PT-NEW");
        WithdrawalBo withdrawal = activeWithdrawal();
        when(withdrawalDao.selectByIdForUpdate(7L)).thenReturn(withdrawal);
        when(paymentTransactionService.getByTransactionNo("PT-OLD", true))
                .thenReturn(old);
        when(paymentTransactionService.getTransferHistory(7L))
                .thenReturn(List.of(current, old));

        assertThat(completionService.apply(providerTransfer(
                "PT-OLD", "NP-OLD", PaymentSubTransactionOutcome.FAILED)))
                .isEqualTo(PaymentSubTransactionStatus.CONFLICT);

        verify(paymentTransactionService, never()).updateById(old);
        verify(withdrawalDao, never()).transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFER_RETRY_PENDING,
                null,
                null,
                null);
    }

    @Test
    void manualAcknowledgementTransitionsTheInitiatingWithdrawal() {
        PaymentTransactionBo transaction = activeAttempt(8L, "PT-1");
        WithdrawalBo withdrawal = activeWithdrawal();
        when(withdrawalDao.selectByIdForUpdate(7L)).thenReturn(withdrawal);
        when(paymentTransactionService.getActiveTransfer(7L, false))
                .thenReturn(transaction);
        when(paymentTransactionService.getByTransactionNo("PT-1", true))
                .thenReturn(transaction);
        when(paymentTransactionService.getTransferHistory(7L))
                .thenReturn(List.of(transaction));
        when(withdrawalDao.transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFERRING,
                null,
                null,
                null)).thenReturn(1);

        completionService.confirmAcknowledged(
                7L, 77L, "Provider portal confirmed");

        verify(withdrawalDao).transitionStatus(
                7L,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFERRING,
                null,
                null,
                null);
    }

    private void arrangeCallback(
            PaymentTransactionBo transaction, WithdrawalBo withdrawal) {
        when(withdrawalDao.selectByIdForUpdate(7L)).thenReturn(withdrawal);
        when(paymentTransactionService.getByTransactionNo(
                transaction.getTransactionNo(), true)).thenReturn(transaction);
        when(paymentTransactionService.getTransferHistory(7L))
                .thenReturn(List.of(transaction));
        when(paymentTransactionService.getActiveTransfer(7L, true))
                .thenReturn(transaction);
    }

    private VerifiedPaymentSubTransaction providerTransfer(
            String transactionNo,
            String paymentNo,
            PaymentSubTransactionOutcome outcome) {
        return new VerifiedPaymentSubTransaction(
                PaymentOperation.TRANSFER,
                transactionNo,
                null,
                outcome,
                paymentNo,
                paymentNo,
                new BigDecimal("100.00"),
                PaymentCompletionSource.PROVIDER,
                null,
                null);
    }

    private PaymentTransactionBo activeAttempt(Long id, String transactionNo) {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(id);
        transaction.setType(PaymentTransactionType.WITHDRAWAL);
        transaction.setOperation(PaymentOperation.TRANSFER);
        transaction.setRefId(7L);
        transaction.setTransactionNo(transactionNo);
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        transaction.setAmount(new BigDecimal("100.00"));
        return transaction;
    }

    private WithdrawalBo activeWithdrawal() {
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setId(7L);
        withdrawal.setCustomerId(6L);
        withdrawal.setStatus(WithdrawalStatus.TRANSFER_INITIATING);
        withdrawal.setAmount(new BigDecimal("110.00"));
        withdrawal.setNetAmount(new BigDecimal("100.00"));
        return withdrawal;
    }
}
