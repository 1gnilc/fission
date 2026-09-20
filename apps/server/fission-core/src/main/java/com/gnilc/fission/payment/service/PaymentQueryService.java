package com.gnilc.fission.payment.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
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
import com.gnilc.fission.payment.strategy.PaymentProviderEndpoints;
import com.gnilc.fission.payment.strategy.exception.PaymentChannelStrategyContractException;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryResult;
import com.gnilc.fission.payment.strategy.exception.PaymentOrderQueryRateLimitedException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import com.gnilc.fission.payment.strategy.exception.UnsupportedPaymentQueryException;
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
        PaymentTransactionBo transaction = requireTransaction(
                transactionNo,
                PaymentTransactionType.DEPOSIT,
                PaymentOperation.COLLECTION);
        PaymentChannelBo channel = paymentChannelService.getForQuery(
                transaction.getPaymentChannelId());
        PaymentChannelStrategy strategy = strategyRegistry.require(
                transaction.getProvider());
        CollectionOrderQueryResult result = execute(
                () -> strategy.queryCollectionOrder(new CollectionOrderQueryRequest(
                        collectionConfig(transaction, channel),
                        transaction.getTransactionNo(),
                        transaction.getAmount(),
                        transaction.getInitiatedAt(),
                        transaction.getProviderTransactionNo())),
                i18nMessageService.get(
                        "system.payment.query.collection.unsupported"),
                i18nMessageService.get(
                        "system.payment.query.collection.failed"));
        return new CollectionOrderQueryVo(
                result.getStatus(),
                result.getProviderTransactionNo(),
                result.getOriginalAmount(),
                result.getPaidAmount(),
                clock.instant());
    }

    /** 使用交易快照事实和当前通道查询配置查询对应的代付订单。 */
    public TransferOrderQueryVo queryTransferOrder(String transactionNo) {
        PaymentTransactionBo transaction = requireTransaction(
                transactionNo,
                PaymentTransactionType.WITHDRAWAL,
                PaymentOperation.TRANSFER);
        PaymentChannelBo channel = paymentChannelService.getForQuery(
                transaction.getPaymentChannelId());
        PaymentChannelStrategy strategy = strategyRegistry.require(
                transaction.getProvider());
        TransferOrderQueryResult result = execute(
                () -> strategy.queryTransferOrder(new TransferOrderQueryRequest(
                        transferConfig(transaction, channel),
                        transaction.getTransactionNo(),
                        transaction.getAmount(),
                        transaction.getInitiatedAt(),
                        transaction.getProviderTransactionNo())),
                i18nMessageService.get(
                        "system.payment.query.transfer.unsupported"),
                i18nMessageService.get(
                        "system.payment.query.transfer.failed"));
        return new TransferOrderQueryVo(
                result.getStatus(),
                result.getProviderTransactionNo(),
                result.getTransferAmount(),
                clock.instant());
    }

    /** 查询当前支付通道的 Mch 余额，并只在成功后刷新可用余额字段。 */
    public MchBalanceQueryVo queryMchBalance(Long paymentChannelId) {
        PaymentChannelBo channel = paymentChannelService
                .getForQuery(paymentChannelId);
        PaymentChannelStrategy strategy = strategyRegistry.require(
                channel.getProvider());
        MchBalanceQueryResult result = execute(
                () -> strategy.queryMchBalance(new MchBalanceQueryRequest(
                        mchBalanceConfig(channel))),
                i18nMessageService.get(
                        "system.payment.query.mchBalance.unsupported"),
                i18nMessageService.get(
                        "system.payment.query.mchBalance.failed"));
        // Provider 查询和验签全部成功后才覆盖旧余额；失败时保留原值。
        paymentChannelService.updateAvailableBalance(
                channel.getId(), result.getAvailableAmount());
        return new MchBalanceQueryVo(
                result.getTotalAmount(),
                result.getFrozenAmount(),
                result.getAvailableAmount(),
                clock.instant());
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
        // 订单事实来自不可变交易快照；Endpoint 来自 Provider 协议，Secret 在查询执行时读取当前通道。
        return transaction;
    }

    private PaymentQueryConfig collectionConfig(
            PaymentTransactionBo transaction,
            PaymentChannelBo channel) {
        URI endpoint = PaymentProviderEndpoints.forProvider(channel.getProvider()).getCollectionOrderQuery();
        if (endpoint == null || channel.getCollectionOrderQuerySecret() == null) {
            return null;
        }
        return new PaymentQueryConfig(
                transaction.getMchId(),
                transaction.getAppId(),
                transaction.getProviderChannelCode(),
                endpoint,
                channel.getCollectionOrderQuerySecret());
    }

    private PaymentQueryConfig transferConfig(
            PaymentTransactionBo transaction,
            PaymentChannelBo channel) {
        URI endpoint = PaymentProviderEndpoints.forProvider(channel.getProvider()).getTransferOrderQuery();
        if (endpoint == null || channel.getTransferOrderQuerySecret() == null) {
            return null;
        }
        return new PaymentQueryConfig(
                transaction.getMchId(),
                transaction.getAppId(),
                transaction.getProviderChannelCode(),
                endpoint,
                channel.getTransferOrderQuerySecret());
    }

    private PaymentQueryConfig mchBalanceConfig(PaymentChannelBo channel) {
        URI endpoint = PaymentProviderEndpoints.forProvider(channel.getProvider()).getMchBalanceQuery();
        if (endpoint == null || channel.getMchBalanceQuerySecret() == null) {
            return null;
        }
        return new PaymentQueryConfig(
                channel.getMchId(),
                channel.getAppId(),
                channel.getProviderChannelCode(),
                endpoint,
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

    private long ceilingSeconds(Duration duration) {
        long millis = duration.toMillis();
        return Math.max(1L, (millis + 999L) / 1000L);
    }

    @FunctionalInterface
    private interface QueryInvocation<T> {
        T execute() throws PaymentQueryException;
    }
}
