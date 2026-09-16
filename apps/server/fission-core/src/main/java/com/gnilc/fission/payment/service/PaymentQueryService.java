package com.gnilc.fission.payment.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.http.PaymentProviderTransportException;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.entity.vo.CollectionOrderQueryVo;
import com.gnilc.fission.payment.entity.vo.MchBalanceQueryVo;
import com.gnilc.fission.payment.entity.vo.TransferOrderQueryVo;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryResult;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryResult;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.exception.PaymentChannelStrategyContractException;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryResult;
import com.gnilc.fission.payment.strategy.exception.PaymentOrderQueryRateLimitedException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import com.gnilc.fission.payment.strategy.exception.UnsupportedPaymentQueryException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;

/**
 * Admin 人工辅助查询的应用编排层。
 *
 * <p>订单查询只读取 Provider 事实，不改变充值或提现状态；余额仅在查询成功后
 * 更新支付通道的最近可用余额。</p>
 */
@Service
public class PaymentQueryService {
    private static final Logger LOGGER = LoggerFactory.getLogger(PaymentQueryService.class);
    private final PaymentTransactionService paymentTransactionService;
    private final PaymentChannelService paymentChannelService;
    private final PaymentChannelStrategyRegistry strategyRegistry;
    private final I18nMessageService i18nMessageService;
    private final Clock clock;

    public PaymentQueryService(
            PaymentTransactionService paymentTransactionService,
            PaymentChannelService paymentChannelService,
            PaymentChannelStrategyRegistry strategyRegistry,
            I18nMessageService i18nMessageService,
            Clock clock) {
        this.paymentTransactionService = paymentTransactionService;
        this.paymentChannelService = paymentChannelService;
        this.strategyRegistry = strategyRegistry;
        this.i18nMessageService = i18nMessageService;
        this.clock = clock;
    }

    /** 使用交易快照事实和当前通道查询配置查询对应的代收订单。 */
    public CollectionOrderQueryVo queryCollectionOrder(String transactionNo) {
        long started = System.nanoTime();
        String reference = PaymentErrorSanitizer.transactionNo(transactionNo);
        String phase = "TRANSACTION_LOOKUP";
        Long paymentChannelId = null;
        PaymentProvider provider = null;
        LOGGER.info("event=payment.query.application.started queryType=COLLECTION_ORDER transactionNo={}", reference);
        try {
            PaymentTransactionBo transaction = requireTransaction(
                    transactionNo,
                    PaymentTransactionType.DEPOSIT,
                    PaymentOperation.COLLECTION);
            provider = transaction.getProvider();
            paymentChannelId = transaction.getPaymentChannelId();
            phase = "CHANNEL_CONFIG";
            LOGGER.debug("event=payment.query.application.step queryType=COLLECTION_ORDER transactionNo={} "
                    + "paymentChannelId={} provider={} phase={}",
                    reference, paymentChannelId, provider, phase);
            PaymentChannelBo channel = paymentChannelService.getForQuery(
                    transaction.getPaymentChannelId());
            phase = "STRATEGY_RESOLVE";
            LOGGER.debug("event=payment.query.application.step queryType=COLLECTION_ORDER transactionNo={} "
                    + "paymentChannelId={} provider={} phase={}",
                    reference, paymentChannelId, provider, phase);
            PaymentChannelStrategy strategy = strategyRegistry.require(
                    transaction.getProvider());
            phase = "QUERY_CONFIG";
            LOGGER.debug("event=payment.query.application.step queryType=COLLECTION_ORDER transactionNo={} "
                    + "paymentChannelId={} provider={} phase={}",
                    reference, paymentChannelId, provider, phase);
            PaymentQueryConfig config = collectionConfig(transaction, channel);
            phase = "PROVIDER_QUERY";
            LOGGER.debug("event=payment.query.application.step queryType=COLLECTION_ORDER transactionNo={} "
                    + "paymentChannelId={} provider={} phase={}",
                    reference, paymentChannelId, provider, phase);
            CollectionOrderQueryResult result = execute(
                    () -> strategy.queryCollectionOrder(new CollectionOrderQueryRequest(
                            config,
                            transaction.getTransactionNo(),
                            transaction.getAmount(),
                            transaction.getInitiatedAt(),
                            transaction.getProviderTransactionNo())),
                    i18nMessageService.get(
                            "system.payment.query.collection.unsupported"),
                    i18nMessageService.get(
                            "system.payment.query.collection.failed"));
            phase = "RESULT_MAPPING";
            LOGGER.debug("event=payment.query.application.step queryType=COLLECTION_ORDER transactionNo={} "
                    + "paymentChannelId={} provider={} phase={}",
                    reference, paymentChannelId, provider, phase);
            var view = new CollectionOrderQueryVo(
                    result.getStatus(),
                    result.getProviderTransactionNo(),
                    result.getOriginalAmount(),
                    result.getPaidAmount(),
                    clock.instant());
            LOGGER.info("event=payment.query.application.completed queryType=COLLECTION_ORDER transactionNo={} "
                    + "paymentChannelId={} provider={} queryResult=SUCCEEDED paymentStatus={} elapsedMs={}",
                    reference, paymentChannelId, provider, result.getStatus(), (System.nanoTime() - started) / 1_000_000);
            return view;
        } catch (RuntimeException exception) {
            logQueryFailure("COLLECTION_ORDER", reference, paymentChannelId, provider, phase, started, exception);
            throw exception;
        }
    }

    /** 使用交易快照事实和当前通道查询配置查询对应的代付订单。 */
    public TransferOrderQueryVo queryTransferOrder(String transactionNo) {
        long started = System.nanoTime();
        String reference = PaymentErrorSanitizer.transactionNo(transactionNo);
        String phase = "TRANSACTION_LOOKUP";
        Long paymentChannelId = null;
        PaymentProvider provider = null;
        LOGGER.info("event=payment.query.application.started queryType=TRANSFER_ORDER transactionNo={}", reference);
        try {
            PaymentTransactionBo transaction = requireTransaction(
                    transactionNo,
                    PaymentTransactionType.WITHDRAWAL,
                    PaymentOperation.TRANSFER);
            provider = transaction.getProvider();
            paymentChannelId = transaction.getPaymentChannelId();
            phase = "CHANNEL_CONFIG";
            LOGGER.debug("event=payment.query.application.step queryType=TRANSFER_ORDER transactionNo={} "
                    + "paymentChannelId={} provider={} phase={}",
                    reference, paymentChannelId, provider, phase);
            PaymentChannelBo channel = paymentChannelService.getForQuery(
                    transaction.getPaymentChannelId());
            phase = "STRATEGY_RESOLVE";
            LOGGER.debug("event=payment.query.application.step queryType=TRANSFER_ORDER transactionNo={} "
                    + "paymentChannelId={} provider={} phase={}",
                    reference, paymentChannelId, provider, phase);
            PaymentChannelStrategy strategy = strategyRegistry.require(
                    transaction.getProvider());
            phase = "QUERY_CONFIG";
            LOGGER.debug("event=payment.query.application.step queryType=TRANSFER_ORDER transactionNo={} "
                    + "paymentChannelId={} provider={} phase={}",
                    reference, paymentChannelId, provider, phase);
            PaymentQueryConfig config = transferConfig(transaction, channel);
            phase = "PROVIDER_QUERY";
            LOGGER.debug("event=payment.query.application.step queryType=TRANSFER_ORDER transactionNo={} "
                    + "paymentChannelId={} provider={} phase={}",
                    reference, paymentChannelId, provider, phase);
            TransferOrderQueryResult result = execute(
                    () -> strategy.queryTransferOrder(new TransferOrderQueryRequest(
                            config,
                            transaction.getTransactionNo(),
                            transaction.getAmount(),
                            transaction.getInitiatedAt(),
                            transaction.getProviderTransactionNo())),
                    i18nMessageService.get(
                            "system.payment.query.transfer.unsupported"),
                    i18nMessageService.get(
                            "system.payment.query.transfer.failed"));
            phase = "RESULT_MAPPING";
            LOGGER.debug("event=payment.query.application.step queryType=TRANSFER_ORDER transactionNo={} "
                    + "paymentChannelId={} provider={} phase={}",
                    reference, paymentChannelId, provider, phase);
            var view = new TransferOrderQueryVo(
                    result.getStatus(),
                    result.getProviderTransactionNo(),
                    result.getTransferAmount(),
                    clock.instant());
            LOGGER.info("event=payment.query.application.completed queryType=TRANSFER_ORDER transactionNo={} "
                    + "paymentChannelId={} provider={} queryResult=SUCCEEDED paymentStatus={} elapsedMs={}",
                    reference, paymentChannelId, provider, result.getStatus(), (System.nanoTime() - started) / 1_000_000);
            return view;
        } catch (RuntimeException exception) {
            logQueryFailure("TRANSFER_ORDER", reference, paymentChannelId, provider, phase, started, exception);
            throw exception;
        }
    }

    /** 查询当前支付通道的 Mch 余额，并只在成功后刷新可用余额字段。 */
    public MchBalanceQueryVo queryMchBalance(Long paymentChannelId) {
        long started = System.nanoTime();
        String phase = "CHANNEL_CONFIG";
        PaymentProvider provider = null;
        LOGGER.info("event=payment.query.application.started queryType=MCH_BALANCE paymentChannelId={}", paymentChannelId);
        try {
            PaymentChannelBo channel = paymentChannelService
                    .getForQuery(paymentChannelId);
            provider = channel.getProvider();
            phase = "STRATEGY_RESOLVE";
            LOGGER.debug("event=payment.query.application.step queryType=MCH_BALANCE paymentChannelId={} "
                    + "provider={} phase={}",
                    paymentChannelId, provider, phase);
            PaymentChannelStrategy strategy = strategyRegistry.require(
                    channel.getProvider());
            phase = "QUERY_CONFIG";
            LOGGER.debug("event=payment.query.application.step queryType=MCH_BALANCE paymentChannelId={} "
                    + "provider={} phase={}",
                    paymentChannelId, provider, phase);
            PaymentQueryConfig config = mchBalanceConfig(channel);
            phase = "PROVIDER_QUERY";
            LOGGER.debug("event=payment.query.application.step queryType=MCH_BALANCE paymentChannelId={} "
                    + "provider={} phase={}",
                    paymentChannelId, provider, phase);
            MchBalanceQueryResult result = execute(
                    () -> strategy.queryMchBalance(new MchBalanceQueryRequest(
                            channel.getId(), config)),
                    i18nMessageService.get(
                            "system.payment.query.mchBalance.unsupported"),
                    i18nMessageService.get(
                            "system.payment.query.mchBalance.failed"));
            LOGGER.info("event=payment.query.provider.completed queryType=MCH_BALANCE paymentChannelId={} "
                    + "provider={} queryResult=SUCCEEDED",
                    paymentChannelId, provider);
            phase = "BALANCE_UPDATE";
            LOGGER.debug("event=payment.query.application.step queryType=MCH_BALANCE paymentChannelId={} "
                    + "provider={} phase={}",
                    paymentChannelId, provider, phase);
            // Only a successful Provider query can replace the stored available balance.
            paymentChannelService.updateAvailableBalance(
                    channel.getId(), result.getAvailableAmount());
            phase = "RESULT_MAPPING";
            LOGGER.debug("event=payment.query.application.step queryType=MCH_BALANCE paymentChannelId={} "
                    + "provider={} phase={}",
                    paymentChannelId, provider, phase);
            var view = new MchBalanceQueryVo(
                    result.getTotalAmount(),
                    result.getFrozenAmount(),
                    result.getAvailableAmount(),
                    clock.instant());
            LOGGER.info("event=payment.query.application.completed queryType=MCH_BALANCE paymentChannelId={} "
                    + "provider={} queryResult=SUCCEEDED balanceUpdate=SAVED elapsedMs={}",
                    paymentChannelId, provider, (System.nanoTime() - started) / 1_000_000);
            return view;
        } catch (RuntimeException exception) {
            logQueryFailure("MCH_BALANCE", "notApplicable", paymentChannelId, provider, phase, started, exception);
            throw exception;
        }
    }

    private PaymentTransactionBo requireTransaction(
            String transactionNo,
            PaymentTransactionType type,
            PaymentOperation operation) {
        PaymentTransactionBo transaction = paymentTransactionService
                .getByTransactionNo(transactionNo, false);
        Preconditions.checkCondition(transaction != null,
                i18nMessageService.get("system.payment.query.transaction.notFound"));
        if (transaction.getType() != type) {
            throw new IllegalStateException(
                    "Payment Query Transaction Type does not match the requested query");
        }
        if (transaction.getOperation() != operation) {
            throw new IllegalStateException(
                    "Payment Query Payment Operation does not match the requested query");
        }
        if (transaction.getProvider() == null) {
            throw new IllegalStateException(
                    "Payment Query Payment Provider is missing");
        }
        if (transaction.getPaymentChannelId() == null) {
            throw new IllegalStateException(
                    "Payment Query Payment Channel ID is missing");
        }
        if (transaction.getAmount() == null) {
            throw new IllegalStateException("Payment Query Amount is missing");
        }
        if (transaction.getInitiatedAt() == null) {
            throw new IllegalStateException(
                    "Payment Query Initiated At is missing");
        }
        // 订单事实来自不可变交易快照；Endpoint 和 Secret 在查询执行时读取当前通道。
        return transaction;
    }

    private PaymentQueryConfig collectionConfig(
            PaymentTransactionBo transaction,
            PaymentChannelBo channel) {
        if (channel.getCollectionOrderQueryEndpoint() == null
                && channel.getCollectionOrderQuerySecret() == null) {
            return null;
        }
        return new PaymentQueryConfig(
                transaction.getMchId(),
                transaction.getAppId(),
                transaction.getProviderChannelCode(),
                URI.create(channel.getCollectionOrderQueryEndpoint()),
                channel.getCollectionOrderQuerySecret());
    }

    private PaymentQueryConfig transferConfig(
            PaymentTransactionBo transaction,
            PaymentChannelBo channel) {
        if (channel.getTransferOrderQueryEndpoint() == null
                && channel.getTransferOrderQuerySecret() == null) {
            return null;
        }
        return new PaymentQueryConfig(
                transaction.getMchId(),
                transaction.getAppId(),
                transaction.getProviderChannelCode(),
                URI.create(channel.getTransferOrderQueryEndpoint()),
                channel.getTransferOrderQuerySecret());
    }

    private PaymentQueryConfig mchBalanceConfig(PaymentChannelBo channel) {
        if (channel.getMchBalanceQueryEndpoint() == null
                && channel.getMchBalanceQuerySecret() == null) {
            return null;
        }
        return new PaymentQueryConfig(
                channel.getMchId(),
                channel.getAppId(),
                channel.getProviderChannelCode(),
                URI.create(channel.getMchBalanceQueryEndpoint()),
                channel.getMchBalanceQuerySecret());
    }

    private <T> T execute(
            QueryInvocation<T> invocation,
            String unsupportedMessage,
            String failedMessage) {
        // 只转换调用方能够处置的查询异常；Redis、MySQL 等 RuntimeException 自然传播。
        try {
            return invocation.execute();
        } catch (UnsupportedPaymentQueryException exception) {
            throw new IllegalConditionException(
                    unsupportedMessage, exception);
        } catch (PaymentOrderQueryRateLimitedException exception) {
            long seconds = ceilingSeconds(exception.getRetryAfter());
            throw new IllegalConditionException(
                    i18nMessageService.get(
                            "system.payment.query.rateLimited", seconds),
                    exception);
        } catch (PaymentQueryExecutionException exception) {
            throw new UnknownErrorException(failedMessage, exception);
        } catch (PaymentQueryException exception) {
            throw new PaymentChannelStrategyContractException(
                    "Unsupported PaymentQueryException subtype", exception);
        }
    }

    private void logQueryFailure(
            String queryType, String transactionNo, Long paymentChannelId, PaymentProvider provider,
            String phase, long started, RuntimeException exception) {
        Throwable cause = exception.getCause();
        if (cause instanceof UnsupportedPaymentQueryException
                || cause instanceof PaymentOrderQueryRateLimitedException) {
            LOGGER.info("event=payment.query.application.stopped queryType={} transactionNo={} paymentChannelId={} "
                    + "provider={} phase={} queryResult={} retryAfterMs={} elapsedMs={}",
                    queryType, transactionNo, paymentChannelId, provider, phase,
                    cause instanceof UnsupportedPaymentQueryException ? "UNSUPPORTED" : "RATE_LIMITED",
                    cause instanceof PaymentOrderQueryRateLimitedException limited ? limited.getRetryAfter().toMillis() : null,
                    (System.nanoTime() - started) / 1_000_000);
            return;
        }
        var logger = cause instanceof PaymentQueryExecutionException
                && !(cause.getCause() instanceof PaymentProviderTransportException) ? LOGGER.atWarn() : LOGGER.atError();
        logger.log("event=payment.query.application.failed queryType={} transactionNo={} paymentChannelId={} "
                + "provider={} phase={} providerQuery={} balanceUpdate={} reason={} elapsedMs={} stack={}",
                queryType, transactionNo, paymentChannelId, provider, phase,
                ("BALANCE_UPDATE".equals(phase) || "RESULT_MAPPING".equals(phase)) ? "SUCCEEDED" : "NOT_COMPLETED",
                "BALANCE_UPDATE".equals(phase) ? "FAILED"
                        : "MCH_BALANCE".equals(queryType) && "RESULT_MAPPING".equals(phase) ? "SAVED" : "NOT_ATTEMPTED",
                PaymentErrorSanitizer.reason(cause instanceof PaymentQueryExecutionException && cause.getCause() != null
                        ? cause.getCause() : exception),
                (System.nanoTime() - started) / 1_000_000, PaymentErrorSanitizer.stackTrace(exception));
    }

    private long ceilingSeconds(Duration duration) {
        long millis = duration.toMillis();
        return Math.max(1L, (millis + 999L) / 1000L);
    }

    @FunctionalInterface
    private interface QueryInvocation<T> {
        T execute() throws PaymentQueryException;
    }
}
