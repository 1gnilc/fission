package com.gnilc.fission.payment.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryResult;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderStatus;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryResult;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryResult;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderStatus;
import com.gnilc.fission.payment.strategy.exception.PaymentOrderQueryRateLimitedException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import com.gnilc.fission.payment.strategy.exception.UnsupportedPaymentQueryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentQueryServiceTest {
    private final PaymentTransactionService paymentTransactionService =
            mock(PaymentTransactionService.class);
    private final PaymentChannelService paymentChannelService =
            mock(PaymentChannelService.class);
    private final PaymentChannelStrategy strategy =
            mock(PaymentChannelStrategy.class);
    private final Clock clock = Clock.fixed(
            Instant.parse("2026-08-20T01:02:03Z"), ZoneOffset.UTC);

    private PaymentQueryService paymentQueryService;

    @BeforeEach
    void setUp() {
        when(strategy.provider()).thenReturn(PaymentProvider.NEKPAY);
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        paymentQueryService = new PaymentQueryService(
                paymentTransactionService,
                paymentChannelService,
                new PaymentChannelStrategyRegistry(java.util.List.of(strategy)),
                new I18nMessageService(source, "en-US"),
                clock);
        when(paymentChannelService.getForQuery(9L)).thenReturn(channel());
    }

    @Test
    void collectionQueryReturnsVerifiedProviderFactsWithoutChangingLocalState()
            throws Exception {
        PaymentTransactionBo transaction = collectionTransaction();
        PaymentChannelBo channel = channel();
        channel.setMchId("current-channel-mch");
        channel.setCollectionOrderQueryEndpoint(
                "https://provider.test/current/query/collection");
        channel.setCollectionOrderQuerySecret("current-query-secret");
        when(paymentTransactionService.getByTransactionNo("DEP-1", false))
                .thenReturn(transaction);
        when(paymentChannelService.getForQuery(9L)).thenReturn(channel);
        when(strategy.queryCollectionOrder(any(CollectionOrderQueryRequest.class)))
                .thenReturn(new CollectionOrderQueryResult(
                        CollectionOrderStatus.SUCCEEDED,
                        "PROVIDER-1",
                        new BigDecimal("100.00"),
                        new BigDecimal("100.00")));

        var result = paymentQueryService.queryCollectionOrder("DEP-1");

        assertThat(result.getStatus()).isEqualTo(CollectionOrderStatus.SUCCEEDED);
        assertThat(result.getProviderTransactionNo()).isEqualTo("PROVIDER-1");
        assertThat(result.getQueriedAt()).isEqualTo(clock.instant());
        ArgumentCaptor<CollectionOrderQueryRequest> request =
                ArgumentCaptor.forClass(CollectionOrderQueryRequest.class);
        verify(strategy).queryCollectionOrder(request.capture());
        assertThat(request.getValue().getConfig().getMchId()).isEqualTo("mch-1");
        assertThat(request.getValue().getConfig().getEndpoint()).hasToString(
                "https://provider.test/current/query/collection");
        assertThat(request.getValue().getConfig().getSecret())
                .isEqualTo("current-query-secret");
        verify(paymentChannelService, never()).updateAvailableBalance(any(), any());
    }

    @Test
    void transferQueryCombinesSnapshotFactsWithTheCurrentCapability()
            throws Exception {
        PaymentTransactionBo transaction = transferTransaction();
        PaymentChannelBo channel = channel();
        channel.setMchId("current-channel-mch");
        channel.setTransferOrderQueryEndpoint(
                "https://provider.test/current/query/transfer");
        channel.setTransferOrderQuerySecret("current-query-secret");
        when(paymentTransactionService.getByTransactionNo("TRF-1", false))
                .thenReturn(transaction);
        when(paymentChannelService.getForQuery(9L)).thenReturn(channel);
        when(strategy.queryTransferOrder(any(TransferOrderQueryRequest.class)))
                .thenReturn(new TransferOrderQueryResult(
                        TransferOrderStatus.PROCESSING,
                        "PROVIDER-2",
                        new BigDecimal("80.00")));

        var result = paymentQueryService.queryTransferOrder("TRF-1");

        assertThat(result.getStatus()).isEqualTo(TransferOrderStatus.PROCESSING);
        ArgumentCaptor<TransferOrderQueryRequest> request =
                ArgumentCaptor.forClass(TransferOrderQueryRequest.class);
        verify(strategy).queryTransferOrder(request.capture());
        assertThat(request.getValue().getConfig().getMchId()).isEqualTo("mch-1");
        assertThat(request.getValue().getConfig().getEndpoint()).hasToString(
                "https://provider.test/current/query/transfer");
        assertThat(request.getValue().getConfig().getSecret())
                .isEqualTo("current-query-secret");
    }

    @Test
    void unsupportedCollectionQueryBecomesAStableAdminBusinessError()
            throws Exception {
        PaymentChannelBo channel = channel();
        channel.setCollectionOrderQueryEndpoint(null);
        channel.setCollectionOrderQuerySecret(null);
        when(paymentTransactionService.getByTransactionNo("DEP-1", false))
                .thenReturn(collectionTransaction());
        when(paymentChannelService.getForQuery(9L)).thenReturn(channel);
        when(strategy.queryCollectionOrder(any(CollectionOrderQueryRequest.class)))
                .thenThrow(new UnsupportedPaymentQueryException());

        assertThatThrownBy(() -> paymentQueryService.queryCollectionOrder("DEP-1"))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage(
                        "The payment channel does not support deposit order queries.");
    }

    @Test
    void rateLimitIncludesTheRoundedUpRetryDelay() throws Exception {
        when(paymentTransactionService.getByTransactionNo("DEP-1", false))
                .thenReturn(collectionTransaction());
        when(strategy.queryCollectionOrder(any(CollectionOrderQueryRequest.class)))
                .thenThrow(new PaymentOrderQueryRateLimitedException(
                        Duration.ofMillis(1201)));

        assertThatThrownBy(() -> paymentQueryService.queryCollectionOrder("DEP-1"))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Query again in 2 seconds.");
    }

    @Test
    void successfulBalanceQueryPersistsOnlyTheAvailableBalance()
            throws Exception {
        PaymentChannelBo channel = channel();
        channel.setMchBalanceQueryEndpoint(
                "https://provider.test/current/query/balance");
        channel.setMchBalanceQuerySecret("current-balance-secret");
        when(paymentChannelService.getForQuery(9L)).thenReturn(channel);
        when(strategy.queryMchBalance(any(MchBalanceQueryRequest.class)))
                .thenReturn(new MchBalanceQueryResult(
                        new BigDecimal("200.00"),
                        new BigDecimal("50.00"),
                        new BigDecimal("150.00")));

        var result = paymentQueryService.queryMchBalance(9L);

        assertThat(result.getAvailableAmount()).isEqualByComparingTo("150.00");
        assertThat(result.getQueriedAt()).isEqualTo(clock.instant());
        verify(paymentChannelService).updateAvailableBalance(
                9L, new BigDecimal("150.00"));
        ArgumentCaptor<MchBalanceQueryRequest> request =
                ArgumentCaptor.forClass(MchBalanceQueryRequest.class);
        verify(strategy).queryMchBalance(request.capture());
        assertThat(request.getValue().getConfig().getMchId()).isEqualTo("mch-1");
        assertThat(request.getValue().getConfig().getProviderChannelCode())
                .isEqualTo("520");
        assertThat(request.getValue().getConfig().getEndpoint()).hasToString(
                "https://provider.test/current/query/balance");
        assertThat(request.getValue().getConfig().getSecret())
                .isEqualTo("current-balance-secret");
    }

    @Test
    void balanceQueryPreservesUnknownTotalAndFrozenAmounts()
            throws Exception {
        when(strategy.queryMchBalance(any(MchBalanceQueryRequest.class)))
                .thenReturn(new MchBalanceQueryResult(
                        null,
                        null,
                        new BigDecimal("150.00")));

        var result = paymentQueryService.queryMchBalance(9L);

        assertThat(result.getTotalAmount()).isNull();
        assertThat(result.getFrozenAmount()).isNull();
        assertThat(result.getAvailableAmount()).isEqualByComparingTo("150.00");
        verify(paymentChannelService).updateAvailableBalance(
                9L, new BigDecimal("150.00"));
    }

    @Test
    void queryFailureDoesNotUpdateTheStoredBalance() throws Exception {
        when(paymentChannelService.getForQuery(9L)).thenReturn(channel());
        when(strategy.queryMchBalance(any(MchBalanceQueryRequest.class)))
                .thenThrow(new PaymentQueryExecutionException(
                        "PROVIDER_RESPONSE_UNTRUSTED", null));

        assertThatThrownBy(() -> paymentQueryService.queryMchBalance(9L))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("Merchant balance query failed.");
        verify(paymentChannelService, never()).updateAvailableBalance(any(), any());
    }

    @Test
    void eachQueryOperationReportsItsOwnUnsupportedAndFailureMessages()
            throws Exception {
        when(paymentTransactionService.getByTransactionNo("DEP-1", false))
                .thenReturn(collectionTransaction());
        when(strategy.queryCollectionOrder(any(CollectionOrderQueryRequest.class)))
                .thenThrow(new PaymentQueryExecutionException(
                        "PROVIDER_RESPONSE_UNTRUSTED", null));
        assertThatThrownBy(() -> paymentQueryService.queryCollectionOrder("DEP-1"))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("Deposit order query failed.");

        when(paymentTransactionService.getByTransactionNo("TRF-1", false))
                .thenReturn(transferTransaction());
        when(strategy.queryTransferOrder(any(TransferOrderQueryRequest.class)))
                .thenThrow(new UnsupportedPaymentQueryException());
        assertThatThrownBy(() -> paymentQueryService.queryTransferOrder("TRF-1"))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage(
                        "The payment channel does not support withdrawal order queries.");

        when(strategy.queryTransferOrder(any(TransferOrderQueryRequest.class)))
                .thenThrow(new PaymentQueryExecutionException(
                        "PROVIDER_RESPONSE_UNTRUSTED", null));
        assertThatThrownBy(() -> paymentQueryService.queryTransferOrder("TRF-1"))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("Withdrawal order query failed.");

        when(strategy.queryMchBalance(any(MchBalanceQueryRequest.class)))
                .thenThrow(new UnsupportedPaymentQueryException());
        assertThatThrownBy(() -> paymentQueryService.queryMchBalance(9L))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage(
                        "The payment channel does not support merchant balance queries.");
    }

    @Test
    void infrastructureFailurePropagatesWithoutBusinessFallback() throws Exception {
        when(paymentChannelService.getForQuery(9L)).thenReturn(channel());
        IllegalStateException failure = new IllegalStateException("Redis unavailable");
        when(strategy.queryMchBalance(any(MchBalanceQueryRequest.class)))
                .thenThrow(failure);

        assertThatThrownBy(() -> paymentQueryService.queryMchBalance(9L)).isSameAs(failure);
        verify(paymentChannelService, never()).updateAvailableBalance(any(), any());
    }

    private PaymentTransactionBo collectionTransaction() {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setType(PaymentTransactionType.DEPOSIT);
        transaction.setOperation(PaymentOperation.COLLECTION);
        transaction.setTransactionNo("DEP-1");
        transaction.setProvider(PaymentProvider.NEKPAY);
        transaction.setPaymentChannelId(9L);
        transaction.setAmount(new BigDecimal("100.00"));
        transaction.setInitiatedAt(Instant.parse("2026-08-20T00:00:00Z"));
        transaction.setMchId("mch-1");
        transaction.setProviderChannelCode("520");
        transaction.setEndpoint("https://provider.test/query");
        transaction.setSecret("secret");
        return transaction;
    }

    private PaymentTransactionBo transferTransaction() {
        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setType(PaymentTransactionType.WITHDRAWAL);
        transaction.setOperation(PaymentOperation.TRANSFER);
        transaction.setTransactionNo("TRF-1");
        transaction.setAmount(new BigDecimal("80.00"));
        transaction.setProviderTransactionNo("PROVIDER-2");
        return transaction;
    }

    private PaymentChannelBo channel() {
        PaymentChannelBo channel = new PaymentChannelBo();
        channel.setId(9L);
        channel.setProvider(PaymentProvider.NEKPAY);
        channel.setMchId("mch-1");
        channel.setProviderChannelCode("520");
        channel.setCollectionOrderQueryEndpoint(
                "https://provider.test/query/collection");
        channel.setCollectionOrderQuerySecret("collection-query-secret");
        channel.setTransferEndpoint("https://provider.test/transfer");
        channel.setTransferSecret("secret");
        channel.setMchBalanceQueryEndpoint(
                "https://provider.test/query/balance");
        channel.setMchBalanceQuerySecret("balance-query-secret");
        return channel;
    }
}
