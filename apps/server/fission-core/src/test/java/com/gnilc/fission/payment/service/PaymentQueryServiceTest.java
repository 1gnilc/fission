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
import ch.qos.logback.classic.Level;
import com.gnilc.fission.payment.PaymentLogCapture;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.mockito.Mockito.doThrow;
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

/** 验证订单事实使用交易快照、查询能力使用当前配置，以及查询失败不会伪装为业务结果或零余额。 */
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
        when(channels.getForQuery(9L)).thenReturn(channel());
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
        when(transactions.getByTransactionNo("DEP-1", false))
                .thenReturn(transaction);
        when(channels.getForQuery(9L)).thenReturn(channel);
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
        ArgumentCaptor<CollectionOrderQueryRequest> request =
                ArgumentCaptor.forClass(CollectionOrderQueryRequest.class);
        verify(strategy).queryCollectionOrder(request.capture());
        assertThat(request.getValue().getConfig().getMchId()).isEqualTo("mch-1");
        assertThat(request.getValue().getConfig().getEndpoint()).hasToString(
                "https://provider.test/current/query/collection");
        assertThat(request.getValue().getConfig().getSecret())
                .isEqualTo("current-query-secret");
        verify(channels, never()).updateAvailableBalance(any(), any());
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
        when(transactions.getByTransactionNo("TRF-1", false))
                .thenReturn(transaction);
        when(channels.getForQuery(9L)).thenReturn(channel);
        when(strategy.queryTransferOrder(any(TransferOrderQueryRequest.class)))
                .thenReturn(new TransferOrderQueryResult(
                        TransferOrderStatus.PROCESSING,
                        "PROVIDER-2",
                        new BigDecimal("80.00")));

        var result = queries.queryTransferOrder("TRF-1");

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
        when(transactions.getByTransactionNo("DEP-1", false))
                .thenReturn(collectionTransaction());
        when(channels.getForQuery(9L)).thenReturn(channel);
        when(strategy.queryCollectionOrder(any(CollectionOrderQueryRequest.class)))
                .thenThrow(new UnsupportedPaymentQueryException());

        assertThatThrownBy(() -> queries.queryCollectionOrder("DEP-1"))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage(
                        "The payment channel does not support deposit order queries.");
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
        channel.setMchBalanceQueryEndpoint(
                "https://provider.test/current/query/balance");
        channel.setMchBalanceQuerySecret("current-balance-secret");
        when(channels.getForQuery(9L)).thenReturn(channel);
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
        ArgumentCaptor<MchBalanceQueryRequest> request =
                ArgumentCaptor.forClass(MchBalanceQueryRequest.class);
        verify(strategy).queryMchBalance(request.capture());
        assertThat(request.getValue().getPaymentChannelId()).isEqualTo(9L);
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

        var result = queries.queryMchBalance(9L);

        assertThat(result.getTotalAmount()).isNull();
        assertThat(result.getFrozenAmount()).isNull();
        assertThat(result.getAvailableAmount()).isEqualByComparingTo("150.00");
        verify(channels).updateAvailableBalance(
                9L, new BigDecimal("150.00"));
    }

    @Test
    void queryFailureDoesNotUpdateTheStoredBalance() throws Exception {
        when(channels.getForQuery(9L)).thenReturn(channel());
        when(strategy.queryMchBalance(any(MchBalanceQueryRequest.class)))
                .thenThrow(new PaymentQueryExecutionException(
                        "PROVIDER_RESPONSE_UNTRUSTED", null));

        assertThatThrownBy(() -> queries.queryMchBalance(9L))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("Merchant balance query failed.");
        verify(channels, never()).updateAvailableBalance(any(), any());
    }

    @Test
    void eachQueryOperationReportsItsOwnUnsupportedAndFailureMessages()
            throws Exception {
        when(transactions.getByTransactionNo("DEP-1", false))
                .thenReturn(collectionTransaction());
        when(strategy.queryCollectionOrder(any(CollectionOrderQueryRequest.class)))
                .thenThrow(new PaymentQueryExecutionException(
                        "PROVIDER_RESPONSE_UNTRUSTED", null));
        assertThatThrownBy(() -> queries.queryCollectionOrder("DEP-1"))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("Deposit order query failed.");

        when(transactions.getByTransactionNo("TRF-1", false))
                .thenReturn(transferTransaction());
        when(strategy.queryTransferOrder(any(TransferOrderQueryRequest.class)))
                .thenThrow(new UnsupportedPaymentQueryException());
        assertThatThrownBy(() -> queries.queryTransferOrder("TRF-1"))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage(
                        "The payment channel does not support withdrawal order queries.");

        when(strategy.queryTransferOrder(any(TransferOrderQueryRequest.class)))
                .thenThrow(new PaymentQueryExecutionException(
                        "PROVIDER_RESPONSE_UNTRUSTED", null));
        assertThatThrownBy(() -> queries.queryTransferOrder("TRF-1"))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("Withdrawal order query failed.");

        when(strategy.queryMchBalance(any(MchBalanceQueryRequest.class)))
                .thenThrow(new UnsupportedPaymentQueryException());
        assertThatThrownBy(() -> queries.queryMchBalance(9L))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage(
                        "The payment channel does not support merchant balance queries.");
    }

    @Test
    void infrastructureFailurePropagatesWithoutBusinessFallback() throws Exception {
        when(channels.getForQuery(9L)).thenReturn(channel());
        IllegalStateException failure = new IllegalStateException("Redis unavailable");
        when(strategy.queryMchBalance(any(MchBalanceQueryRequest.class)))
                .thenThrow(failure);

        assertThatThrownBy(() -> queries.queryMchBalance(9L)).isSameAs(failure);
        verify(channels, never()).updateAvailableBalance(any(), any());
    }

    @Test
    void mismatchedTransactionTypeIdentifiesTheSnapshotFact() {
        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setType(PaymentTransactionType.WITHDRAWAL);

        assertInvalidCollectionSnapshot(
                transaction,
                "Payment Query Transaction Type does not match the requested query");
    }

    @Test
    void mismatchedPaymentOperationIdentifiesTheSnapshotFact() {
        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setOperation(PaymentOperation.TRANSFER);

        assertInvalidCollectionSnapshot(
                transaction,
                "Payment Query Payment Operation does not match the requested query");
    }

    @Test
    void missingPaymentProviderIdentifiesTheSnapshotFact() {
        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setProvider(null);

        assertInvalidCollectionSnapshot(
                transaction,
                "Payment Query Payment Provider is missing");
    }

    @Test
    void missingPaymentChannelIdIdentifiesTheSnapshotFact() {
        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setPaymentChannelId(null);

        assertInvalidCollectionSnapshot(
                transaction,
                "Payment Query Payment Channel ID is missing");
    }

    @Test
    void missingAmountIdentifiesTheSnapshotFact() {
        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setAmount(null);

        assertInvalidCollectionSnapshot(
                transaction,
                "Payment Query Amount is missing");
    }

    @Test
    void missingInitiatedAtIdentifiesTheSnapshotFact() {
        PaymentTransactionBo transaction = collectionTransaction();
        transaction.setInitiatedAt(null);

        assertInvalidCollectionSnapshot(
                transaction,
                "Payment Query Initiated At is missing");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void expectedQueryStopsUseInfoWithoutFailureStacks(boolean rateLimited) throws Exception {
        when(transactions.getByTransactionNo("DEP-1", false)).thenReturn(collectionTransaction());
        when(strategy.queryCollectionOrder(any())).thenThrow(rateLimited
                ? new PaymentOrderQueryRateLimitedException(Duration.ofMillis(1201))
                : new UnsupportedPaymentQueryException());
        try (PaymentLogCapture logs = new PaymentLogCapture(Level.INFO)) {
            assertThatThrownBy(() -> queries.queryCollectionOrder("DEP-1"))
                    .isInstanceOf(IllegalConditionException.class);
            assertThat(logs.messages()).contains("queryResult=" + (rateLimited ? "RATE_LIMITED" : "UNSUPPORTED"))
                    .doesNotContain("stack=", "secret");
            if (rateLimited) assertThat(logs.messages()).contains("retryAfterMs=1201");
            assertThat(logs.messages(Level.WARN)).isEmpty();
            assertThat(logs.messages(Level.ERROR)).isEmpty();
        }
    }

    @Test
    void failedPaymentStateIsStillASuccessfulQuery() throws Exception {
        when(transactions.getByTransactionNo("TRF-1", false)).thenReturn(transferTransaction());
        when(strategy.queryTransferOrder(any())).thenReturn(new TransferOrderQueryResult(
                TransferOrderStatus.FAILED, "PROVIDER-2", new BigDecimal("80")));
        try (PaymentLogCapture logs = new PaymentLogCapture(Level.INFO)) {
            assertThat(queries.queryTransferOrder("TRF-1").getStatus()).isEqualTo(TransferOrderStatus.FAILED);
            assertThat(logs.messages(Level.INFO)).anySatisfy(message -> assertThat(message)
                    .contains("queryResult=SUCCEEDED", "paymentStatus=FAILED", "transactionNo=TRF-1"));
            assertThat(logs.messages(Level.ERROR)).isEmpty();
            assertThat(logs.messages(Level.WARN)).isEmpty();
        }
        verify(transactions, never()).updateById(any());
        verify(channels, never()).updateAvailableBalance(any(), any());
    }

    @Test
    void balancePersistenceFailurePreservesProviderSuccessAndOriginalException() throws Exception {
        when(strategy.queryMchBalance(any())).thenReturn(new MchBalanceQueryResult(null, null, BigDecimal.TEN));
        IllegalStateException failure = new IllegalStateException("balance save failed", new IllegalArgumentException("secret=private-value"));
        doThrow(failure).when(channels).updateAvailableBalance(9L, BigDecimal.TEN);
        try (PaymentLogCapture logs = new PaymentLogCapture(Level.INFO)) {
            assertThatThrownBy(() -> queries.queryMchBalance(9L)).isSameAs(failure);
            assertThat(logs.messages(Level.ERROR)).singleElement().asString()
                    .contains("paymentChannelId=9", "phase=BALANCE_UPDATE", "providerQuery=SUCCEEDED",
                            "balanceUpdate=FAILED", "Caused by:")
                    .doesNotContain("private-value");
            assertThat(logs.messages()).doesNotContain("event=payment.query.application.completed");
        }
        verify(strategy).queryMchBalance(any());
        verify(channels).updateAvailableBalance(9L, BigDecimal.TEN);
    }

    @Test
    void invalidCurrentEndpointFailsDuringConfigBeforeCallingProvider() throws Exception {
        when(transactions.getByTransactionNo("DEP-1", false)).thenReturn(collectionTransaction());
        PaymentChannelBo channel = channel();
        channel.setCollectionOrderQueryEndpoint("https://provider.test/invalid uri?secret=private-value");
        when(channels.getForQuery(9L)).thenReturn(channel);
        try (PaymentLogCapture logs = new PaymentLogCapture(Level.INFO)) {
            assertThatThrownBy(() -> queries.queryCollectionOrder("DEP-1")).isInstanceOf(IllegalArgumentException.class);
            assertThat(logs.messages(Level.ERROR)).singleElement().asString()
                    .contains("phase=QUERY_CONFIG", "paymentChannelId=9").doesNotContain("private-value");
        }
        verify(strategy, never()).queryCollectionOrder(any());
    }

    private void assertInvalidCollectionSnapshot(
            PaymentTransactionBo transaction,
            String message) {
        when(transactions.getByTransactionNo("DEP-1", false))
                .thenReturn(transaction);

        assertThatThrownBy(() -> queries.queryCollectionOrder("DEP-1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(message);

        verify(channels, never()).getForQuery(any());
        try {
            verify(strategy, never()).queryCollectionOrder(any());
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }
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
