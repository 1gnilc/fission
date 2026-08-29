package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentBankRouting;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.service.ProviderCallbackUrlFactory;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WithdrawalTransferClaimServiceTest {
    @Test
    void createSnapshotsTheSelectedProvidersBankCode() {
        WithdrawalDao withdrawals = mock(WithdrawalDao.class);
        PaymentBankService banks = mock(PaymentBankService.class);
        PaymentChannelService channels = mock(PaymentChannelService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        ProviderCallbackUrlFactory callbackUrls =
                mock(ProviderCallbackUrlFactory.class);
        I18nMessageService messages = mock(I18nMessageService.class);
        when(messages.get(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        WithdrawalBo withdrawal = validWithdrawal();
        when(withdrawals.selectByIdForUpdate(7L)).thenReturn(withdrawal);
        when(banks.requireRouting(44L)).thenReturn(new PaymentBankRouting(
                44L,
                "Access Bank",
                Map.of(PaymentProvider.NEKPAY, "NGR044")));
        when(channels.getEnabled(3L)).thenReturn(channel());
        when(transactions.save(any(PaymentTransactionBo.class))).thenReturn(true);
        when(withdrawals.transitionStatus(
                any(), any(), any(), any(), any(), any())).thenReturn(1);
        when(callbackUrls.create(any(), anyString()))
                .thenReturn(URI.create("https://callback.example.test/transfer"));
        WithdrawalTransferClaimService service = new WithdrawalTransferClaimService(
                withdrawals,
                banks,
                channels,
                transactions,
                callbackUrls,
                Clock.fixed(Instant.parse("2026-08-18T00:00:00Z"), ZoneOffset.UTC),
                messages);

        WithdrawalTransferClaim claim = service.create(7L, 3L);

        assertThat(claim.getTransaction().getProviderBankCode())
                .isEqualTo("NGR044");
        assertThat(claim.getRequest().getRecipient().getProviderBankCode())
                .isEqualTo("NGR044");
    }

    @Test
    void createUsesSuppayCollectionSecretForResponseVerification() {
        WithdrawalDao withdrawals = mock(WithdrawalDao.class);
        PaymentBankService banks = mock(PaymentBankService.class);
        PaymentChannelService channels = mock(PaymentChannelService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        ProviderCallbackUrlFactory callbackUrls =
                mock(ProviderCallbackUrlFactory.class);
        I18nMessageService messages = mock(I18nMessageService.class);
        when(messages.get(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        WithdrawalBo withdrawal = validWithdrawal();
        PaymentChannelBo channel = channel();
        channel.setProvider(PaymentProvider.SUPPAY);
        channel.setCollectionSecret("synthetic-collection-secret");
        when(withdrawals.selectByIdForUpdate(7L)).thenReturn(withdrawal);
        when(banks.requireRouting(44L)).thenReturn(new PaymentBankRouting(
                44L,
                "Access Bank",
                Map.of(PaymentProvider.SUPPAY, "044")));
        when(channels.getEnabled(3L)).thenReturn(channel);
        when(channels.getById(3L)).thenReturn(channel);
        when(transactions.save(any(PaymentTransactionBo.class))).thenReturn(true);
        when(withdrawals.transitionStatus(
                any(), any(), any(), any(), any(), any())).thenReturn(1);
        when(callbackUrls.create(any(), anyString()))
                .thenReturn(URI.create("https://callback.example.test/transfer"));
        WithdrawalTransferClaimService service = new WithdrawalTransferClaimService(
                withdrawals,
                banks,
                channels,
                transactions,
                callbackUrls,
                Clock.fixed(
                        Instant.parse("2026-08-18T00:00:00Z"),
                        ZoneOffset.UTC),
                messages);

        WithdrawalTransferClaim claim = service.create(7L, 3L);

        assertThat(claim.getTransaction().getSecret())
                .isEqualTo("synthetic-transfer-secret");
        assertThat(claim.getRequest().getConfig()
                .getCollectionSecret())
                .isEqualTo("synthetic-collection-secret");
    }

    @Test
    void localRequestErrorsDoNotPersistOrClaim() {
        WithdrawalDao withdrawals = mock(WithdrawalDao.class);
        PaymentBankService banks = mock(PaymentBankService.class);
        PaymentChannelService channels = mock(PaymentChannelService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        ProviderCallbackUrlFactory callbackUrls =
                mock(ProviderCallbackUrlFactory.class);
        I18nMessageService messages = mock(I18nMessageService.class);
        when(messages.get(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(withdrawals.selectByIdForUpdate(7L)).thenReturn(withdrawal());
        when(banks.requireRouting(44L)).thenReturn(new PaymentBankRouting(
                44L,
                "Access Bank",
                Map.of(PaymentProvider.NEKPAY, "NGR044")));
        when(channels.getEnabled(3L))
                .thenReturn(channel());
        when(transactions.save(any(PaymentTransactionBo.class))).thenReturn(true);
        when(callbackUrls.create(any(), anyString()))
                .thenReturn(URI.create("https://callback.example.test/transfer"));
        WithdrawalTransferClaimService service = new WithdrawalTransferClaimService(
                withdrawals,
                banks,
                channels,
                transactions,
                callbackUrls,
                Clock.fixed(Instant.parse("2026-08-18T00:00:00Z"), ZoneOffset.UTC),
                messages);

        assertThatThrownBy(() -> service.create(7L, 3L))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("system.withdrawal.transfer.result.invalid");

        verify(transactions, never()).save(any(PaymentTransactionBo.class));
        verify(withdrawals, never()).transitionStatus(
                any(), any(), any(), any(), any(), any());
    }

    @Test
    void createRejectsAnUnsupportedProviderBeforePersistingTheAttempt() {
        WithdrawalDao withdrawals = mock(WithdrawalDao.class);
        PaymentBankService banks = mock(PaymentBankService.class);
        PaymentChannelService channels = mock(PaymentChannelService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        ProviderCallbackUrlFactory callbackUrls =
                mock(ProviderCallbackUrlFactory.class);
        I18nMessageService messages = mock(I18nMessageService.class);
        when(messages.get(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(withdrawals.selectByIdForUpdate(7L)).thenReturn(validWithdrawal());
        when(banks.requireRouting(44L)).thenReturn(new PaymentBankRouting(
                44L,
                "Access Bank",
                Map.of(PaymentProvider.WATCHPAY, "NGR044")));
        when(channels.getEnabled(3L)).thenReturn(channel());
        WithdrawalTransferClaimService service = new WithdrawalTransferClaimService(
                withdrawals,
                banks,
                channels,
                transactions,
                callbackUrls,
                Clock.fixed(Instant.parse("2026-08-18T00:00:00Z"), ZoneOffset.UTC),
                messages);

        assertThatThrownBy(() -> service.create(7L, 3L))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("system.withdrawal.transfer.channel.unavailable");

        verify(transactions, never()).save(any(PaymentTransactionBo.class));
        verifyNoInteractions(callbackUrls);
    }

    @Test
    void retryUsesBankCodeSnapshotAndCurrentSuppayCollectionSecret() {
        WithdrawalDao withdrawals = mock(WithdrawalDao.class);
        PaymentBankService banks = mock(PaymentBankService.class);
        PaymentChannelService channels = mock(PaymentChannelService.class);
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        ProviderCallbackUrlFactory callbackUrls =
                mock(ProviderCallbackUrlFactory.class);
        I18nMessageService messages = mock(I18nMessageService.class);
        when(messages.get(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        WithdrawalBo withdrawal = validWithdrawal();
        withdrawal.setStatus(WithdrawalStatus.TRANSFER_INITIATING);
        PaymentTransactionBo transaction = transaction("OLD-PROVIDER-CODE");
        transaction.setProvider(PaymentProvider.SUPPAY);
        transaction.setPaymentChannelId(3L);
        PaymentChannelBo channel = channel();
        channel.setProvider(PaymentProvider.SUPPAY);
        channel.setCollectionSecret("current-collection-secret");
        when(withdrawals.selectById(7L)).thenReturn(withdrawal);
        when(transactions.getActiveTransfer(7L, false)).thenReturn(transaction);
        when(transactions.getTransferHistory(7L)).thenReturn(List.of(transaction));
        when(channels.getById(3L)).thenReturn(channel);
        WithdrawalTransferClaimService service = new WithdrawalTransferClaimService(
                withdrawals,
                banks,
                channels,
                transactions,
                callbackUrls,
                Clock.fixed(Instant.parse("2026-08-18T00:00:00Z"), ZoneOffset.UTC),
                messages);

        WithdrawalTransferClaim claim = service.loadForInvocation(7L);

        assertThat(claim.getRequest().getRecipient().getProviderBankCode())
                .isEqualTo("OLD-PROVIDER-CODE");
        assertThat(claim.getRequest().getConfig().getCollectionSecret())
                .isEqualTo("current-collection-secret");
        verifyNoInteractions(banks);
    }

    private WithdrawalBo withdrawal() {
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setId(7L);
        withdrawal.setPaymentBankId(44L);
        withdrawal.setAccountHolder("Test Recipient");
        withdrawal.setAccountNumber(" ");
        withdrawal.setNetAmount(new BigDecimal("100.00"));
        withdrawal.setStatus(WithdrawalStatus.APPROVED);
        return withdrawal;
    }

    private WithdrawalBo validWithdrawal() {
        WithdrawalBo withdrawal = withdrawal();
        withdrawal.setAccountNumber("0001112223");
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

    private PaymentTransactionBo transaction(String providerBankCode) {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(8L);
        transaction.setType(PaymentTransactionType.WITHDRAWAL);
        transaction.setRefId(7L);
        transaction.setOperation(PaymentOperation.TRANSFER);
        transaction.setTransactionNo("TXN-7");
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        transaction.setAmount(new BigDecimal("100.00"));
        transaction.setInitiatedAt(Instant.parse("2026-08-18T00:00:00Z"));
        transaction.setCallbackUrl("https://callback.example.test/transfer");
        transaction.setProviderChannelCode("520");
        transaction.setProviderBankCode(providerBankCode);
        transaction.setMchId("merchant-test");
        transaction.setEndpoint("https://provider.example.test/transfer");
        transaction.setSecret("synthetic-transfer-secret");
        return transaction;
    }
}
