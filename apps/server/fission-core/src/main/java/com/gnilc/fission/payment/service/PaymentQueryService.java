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
import com.gnilc.fission.payment.strategy.CollectionChannelConfig;
import com.gnilc.fission.payment.strategy.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.CollectionOrderQueryResult;
import com.gnilc.fission.payment.strategy.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.MchBalanceQueryResult;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyContractException;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.payment.strategy.TransferChannelConfig;
import com.gnilc.fission.payment.strategy.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.TransferOrderQueryResult;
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

    /** 使用 Payment Transaction Snapshot 查询对应的代收订单。 */
    public CollectionOrderQueryVo queryCollectionOrder(String transactionNo) {
        PaymentTransactionBo transaction = requireTransaction(
                transactionNo,
                PaymentTransactionType.DEPOSIT,
                PaymentOperation.COLLECTION);
        PaymentChannelStrategy strategy = strategyRegistry.require(
                transaction.getProvider());
        CollectionOrderQueryResult result = execute(() ->
                strategy.queryCollectionOrder(new CollectionOrderQueryRequest(
                        collectionConfig(transaction),
                        transaction.getTransactionNo(),
                        transaction.getAmount(),
                        transaction.getInitiatedAt(),
                        transaction.getProviderTransactionNo())));
        return new CollectionOrderQueryVo(
                result.getStatus(),
                result.getProviderTransactionNo(),
                result.getOriginalAmount(),
                result.getPaidAmount(),
                clock.instant());
    }

    /** 使用 Payment Transaction Snapshot 查询对应的代付订单。 */
    public TransferOrderQueryVo queryTransferOrder(String transactionNo) {
        PaymentTransactionBo transaction = requireTransaction(
                transactionNo,
                PaymentTransactionType.WITHDRAWAL,
                PaymentOperation.TRANSFER);
        PaymentChannelStrategy strategy = strategyRegistry.require(
                transaction.getProvider());
        TransferOrderQueryResult result = execute(() ->
                strategy.queryTransferOrder(new TransferOrderQueryRequest(
                        transferConfig(transaction),
                        transaction.getTransactionNo(),
                        transaction.getAmount(),
                        transaction.getInitiatedAt(),
                        transaction.getProviderTransactionNo())));
        return new TransferOrderQueryVo(
                result.getStatus(),
                result.getProviderTransactionNo(),
                result.getTransferAmount(),
                clock.instant());
    }

    /** 查询当前支付通道的 Mch 余额，并只在成功后刷新可用余额字段。 */
    public MchBalanceQueryVo queryMchBalance(Long paymentChannelId) {
        PaymentChannelBo channel = paymentChannelService
                .getForMchBalanceQuery(paymentChannelId);
        PaymentChannelStrategy strategy = strategyRegistry.require(
                channel.getProvider());
        MchBalanceQueryResult result = execute(() ->
                strategy.queryMchBalance(new MchBalanceQueryRequest(
                        new TransferChannelConfig(
                                channel.getMchId(),
                                channel.getProviderChannelCode(),
                                URI.create(channel.getTransferEndpoint()),
                                channel.getTransferSecret()))));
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
                message("transaction.notFound"));
        if (transaction.getType() != type
                || transaction.getOperation() != operation
                || transaction.getProvider() == null
                || transaction.getAmount() == null
                || transaction.getInitiatedAt() == null) {
            throw new IllegalStateException(
                    "Payment Query Transaction Snapshot is invalid");
        }
        // 查询固定使用交易创建时的 Snapshot，不能回读后来修改的通道配置。
        return transaction;
    }

    private CollectionChannelConfig collectionConfig(
            PaymentTransactionBo transaction) {
        return new CollectionChannelConfig(
                transaction.getMchId(),
                transaction.getProviderChannelCode(),
                URI.create(transaction.getEndpoint()),
                transaction.getSecret());
    }

    private TransferChannelConfig transferConfig(
            PaymentTransactionBo transaction) {
        return new TransferChannelConfig(
                transaction.getMchId(),
                transaction.getProviderChannelCode(),
                URI.create(transaction.getEndpoint()),
                transaction.getSecret());
    }

    private <T> T execute(QueryInvocation<T> invocation) {
        // 只转换调用方能够处置的查询异常；Redis、MySQL 等 RuntimeException 自然传播。
        try {
            return invocation.execute();
        } catch (UnsupportedPaymentQueryException exception) {
            throw new IllegalConditionException(
                    message("unsupported"), exception);
        } catch (PaymentOrderQueryRateLimitedException exception) {
            long seconds = ceilingSeconds(exception.getRetryAfter());
            throw new IllegalConditionException(
                    i18nMessageService.get(
                            "system.payment.query.rateLimited", seconds),
                    exception);
        } catch (PaymentQueryExecutionException exception) {
            throw new UnknownErrorException(message("failed"), exception);
        } catch (PaymentQueryException exception) {
            throw new PaymentChannelStrategyContractException(
                    "Unsupported PaymentQueryException subtype", exception);
        }
    }

    private long ceilingSeconds(Duration duration) {
        long millis = duration.toMillis();
        return Math.max(1L, (millis + 999L) / 1000L);
    }

    private String message(String suffix) {
        return i18nMessageService.get("system.payment.query." + suffix);
    }

    @FunctionalInterface
    private interface QueryInvocation<T> {
        T execute() throws PaymentQueryException;
    }
}
