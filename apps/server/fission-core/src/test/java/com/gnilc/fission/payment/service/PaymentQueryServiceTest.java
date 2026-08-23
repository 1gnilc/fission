package com.gnilc.fission.payment.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.strategy.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.CollectionOrderQueryResult;
import com.gnilc.fission.payment.strategy.CollectionOrderStatus;
import com.gnilc.fission.payment.strategy.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.MchBalanceQueryResult;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.payment.strategy.exception.PaymentOrderQueryRateLimitedException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import com.gnilc.fission.payment.strategy.exception.UnsupportedPaymentQueryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
    private final PaymentTransactionService transactions =
            mock(PaymentTransactionService.class);
    private final PaymentChannelService channels =
            mock(PaymentChannelService.class);
    private final PaymentChannelStrategy strategy =
            mock(PaymentChannelStrategy.class);
    private final Clock clock = Clock.fixed(
            Instant.parse("2026-08-20T01:02:03Z"), ZoneOffset.UTC);

    private PaymentQueryService queries;

    @BeforeEach
    void setUp() {
        when(strategy.provider()).thenReturn(PaymentProvider.NEKPAY);
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        queries = new PaymentQueryService(
                transactions,
                channels,
                new PaymentChannelStrategyRegistry(java.util.List.of(strategy)),
                new I18nMessageService(source, "en-US"),
                clock);
    }

    @Test
    void collectionQueryReturnsVerifiedProviderFactsWithoutChangingLocalState()
            throws Exception {
        PaymentTransactionBo transaction = collectionTransaction();
        when(transactions.getByTransactionNo("DEP-1", false))
                .thenReturn(transaction);
        when(strategy.queryCollectionOrder(any(CollectionOrderQueryRequest.class)))
                .thenReturn(new CollectionOrderQueryResult(
                        CollectionOrderStatus.SUCCEEDED,
                        "PROVIDER-1",
                        new BigDecimal("100.00"),
                        new BigDecimal("100.00")));

        var result = queries.queryCollectionOrder("DEP-1");

        assertThat(result.getStatus()).isEqualTo(CollectionOrderStatus.SUCCEEDED);
        assertThat(result.getProviderTransactionNo()).isEqualTo("PROVIDER-1");
        assertThat(result.getQueriedAt()).isEqualTo(clock.instant());
        verify(channels, never()).updateAvailableBalance(any(), any());
    }

    @Test
    void unsupportedCollectionQueryBecomesAStableAdminBusinessError()
            throws Exception {
        when(transactions.getByTransactionNo("DEP-1", false))
                .thenReturn(collectionTransaction());
        when(strategy.queryCollectionOrder(any(CollectionOrderQueryRequest.class)))
                .thenThrow(new UnsupportedPaymentQueryException());

        assertThatThrownBy(() -> queries.queryCollectionOrder("DEP-1"))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The payment channel does not support this query.");
    }

    @Test
    void rateLimitIncludesTheRoundedUpRetryDelay() throws Exception {
        when(transactions.getByTransactionNo("DEP-1", false))
                .thenReturn(collectionTransaction());
        when(strategy.queryCollectionOrder(any(CollectionOrderQueryRequest.class)))
                .thenThrow(new PaymentOrderQueryRateLimitedException(
                        Duration.ofMillis(1201)));

        assertThatThrownBy(() -> queries.queryCollectionOrder("DEP-1"))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Query again in 2 seconds.");
    }

    @Test
    void successfulBalanceQueryPersistsOnlyTheAvailableBalance()
            throws Exception {
        PaymentChannelBo channel = channel();
        when(channels.getForMchBalanceQuery(9L)).thenReturn(channel);
        when(strategy.queryMchBalance(any(MchBalanceQueryRequest.class)))
                .thenReturn(new MchBalanceQueryResult(
                        new BigDecimal("200.00"),
                        new BigDecimal("50.00"),
                        new BigDecimal("150.00")));

        var result = queries.queryMchBalance(9L);

        assertThat(result.getAvailableAmount()).isEqualByComparingTo("150.00");
        assertThat(result.getQueriedAt()).isEqualTo(clock.instant());
        verify(channels).updateAvailableBalance(
                9L, new BigDecimal("150.00"));
    }

    @Test
    void queryFailureDoesNotUpdateTheStoredBalance() throws Exception {
        when(channels.getForMchBalanceQuery(9L)).thenReturn(channel());
        when(strategy.queryMchBalance(any(MchBalanceQueryRequest.class)))
                .thenThrow(new PaymentQueryExecutionException(
                        "PROVIDER_RESPONSE_UNTRUSTED", null));

        assertThatThrownBy(() -> queries.queryMchBalance(9L))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage(
                        "A trusted payment channel query result could not be obtained.");
        verify(channels, never()).updateAvailableBalance(any(), any());
    }

    @Test
    void infrastructureFailurePropagatesWithoutBusinessFallback() throws Exception {
        when(channels.getForMchBalanceQuery(9L)).thenReturn(channel());
        IllegalStateException failure = new IllegalStateException("Redis unavailable");
        when(strategy.queryMchBalance(any(MchBalanceQueryRequest.class)))
                .thenThrow(failure);

        assertThatThrownBy(() -> queries.queryMchBalance(9L)).isSameAs(failure);
        verify(channels, never()).updateAvailableBalance(any(), any());
    }

    private PaymentTransactionBo collectionTransaction() {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setType(PaymentTransactionType.DEPOSIT);
        transaction.setOperation(PaymentOperation.COLLECTION);
        transaction.setTransactionNo("DEP-1");
        transaction.setProvider(PaymentProvider.NEKPAY);
        transaction.setAmount(new BigDecimal("100.00"));
        transaction.setInitiatedAt(Instant.parse("2026-08-20T00:00:00Z"));
        transaction.setMchId("mch-1");
        transaction.setProviderChannelCode("520");
        transaction.setEndpoint("https://provider.test/query");
        transaction.setSecret("secret");
        return transaction;
    }

    private PaymentChannelBo channel() {
        PaymentChannelBo channel = new PaymentChannelBo();
        channel.setId(9L);
        channel.setProvider(PaymentProvider.NEKPAY);
        channel.setMchId("mch-1");
        channel.setProviderChannelCode("520");
        channel.setTransferEndpoint("https://provider.test/transfer");
        channel.setTransferSecret("secret");
        return channel;
    }
}
