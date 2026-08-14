package com.gnilc.novum.deposit.service;

import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DepositPersistenceServiceTest {
    private final DepositRecordService deposits = mock(DepositRecordService.class);
    private final PaymentTransactionService transactions =
            mock(PaymentTransactionService.class);
    private final I18nMessageService messages = mock(I18nMessageService.class);
    private final DepositPersistenceService persistence = new DepositPersistenceService(
            deposits, transactions, messages);

    @Test
    void createPersistsTheDepositBeforeLinkingItsPaymentTransaction() {
        DepositBo deposit = new DepositBo();
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        when(deposits.save(deposit)).thenAnswer(invocation -> {
            deposit.setId(7L);
            return true;
        });
        when(transactions.save(transaction)).thenReturn(true);

        DepositRecords records = persistence.create(deposit, transaction);

        assertThat(records.deposit()).isSameAs(deposit);
        assertThat(records.transaction()).isSameAs(transaction);
        assertThat(transaction.getDepositId()).isEqualTo(7L);
        var order = org.mockito.Mockito.inOrder(deposits, transactions);
        order.verify(deposits).save(deposit);
        order.verify(transactions).save(transaction);
    }

    @Test
    void createStopsBeforeTheTransactionWhenDepositPersistenceFails() {
        when(deposits.save(any())).thenReturn(false);
        when(messages.get("system.deposit.create.failed")).thenReturn("create failed");

        assertThatThrownBy(() -> persistence.create(
                new DepositBo(), new PaymentTransactionBo()))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("create failed");

        verify(transactions, never()).save(any());
    }
}
