package com.gnilc.novum.withdrawal.service;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.payment.entity.bo.PaymentChannelBo;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import com.gnilc.novum.payment.service.PaymentChannelService;
import com.gnilc.novum.payment.service.PaymentTransactionService;
import com.gnilc.novum.payment.service.ProviderCallbackUrlFactory;
import com.gnilc.novum.withdrawal.dao.WithdrawalDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WithdrawalTransferClaimServiceTest {
    @Test
    void localRequestErrorsDoNotPersistOrClaim() {
        WithdrawalDao withdrawals = mock(WithdrawalDao.class);
        PaymentChannelService channels = mock(PaymentChannelService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        ProviderCallbackUrlFactory callbackUrls =
                mock(ProviderCallbackUrlFactory.class);
        I18nMessageService messages = mock(I18nMessageService.class);
        when(messages.get(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(withdrawals.selectByIdForUpdate(7L)).thenReturn(withdrawal());
        when(channels.getEnabled(PaymentProvider.NEKPAY, "520"))
                .thenReturn(channel());
        when(transactions.save(any(PaymentTransactionBo.class))).thenReturn(true);
        when(callbackUrls.create(any(), anyString()))
                .thenReturn(URI.create("https://callback.example.test/transfer"));
        WithdrawalTransferClaimService service = new WithdrawalTransferClaimService(
                withdrawals,
                channels,
                transactions,
                callbackUrls,
                Clock.fixed(Instant.parse("2026-08-18T00:00:00Z"), ZoneOffset.UTC),
                messages);

        assertThatThrownBy(() -> service.claim(7L))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("system.withdrawal.transfer.result.invalid");

        verify(transactions, never()).save(any(PaymentTransactionBo.class));
        verify(withdrawals, never()).transitionStatus(
                any(), any(), any(), any(), any(), any());
    }

    private WithdrawalBo withdrawal() {
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setId(7L);
        withdrawal.setProvider(PaymentProvider.NEKPAY);
        withdrawal.setProviderChannelCode("520");
        withdrawal.setAccountHolder("Test Recipient");
        withdrawal.setAccountNumber(" ");
        withdrawal.setBankCode("NGR044");
        withdrawal.setNetAmount(new BigDecimal("100.00"));
        withdrawal.setStatus(WithdrawalStatus.APPROVED);
        return withdrawal;
    }

    private PaymentChannelBo channel() {
        PaymentChannelBo channel = new PaymentChannelBo();
        channel.setId(3L);
        channel.setTitle("NekPay Test");
        channel.setProvider(PaymentProvider.NEKPAY);
        channel.setProviderChannelCode("520");
        channel.setMchId("merchant-test");
        channel.setTransferEndpoint("https://provider.example.test/transfer");
        channel.setTransferSecret("synthetic-transfer-secret");
        channel.setEnabled(true);
        return channel;
    }
}
