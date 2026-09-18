package com.gnilc.fission.payment.callback;

import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.PaymentTransactionNumbers;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import lombok.Value;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 按不可变交易号解析回调所需的 Provider、商户及验签快照，不查询当前通道来替代历史事实。 */
@Component
final class ProviderCallbackRouteResolver {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            ProviderCallbackRouteResolver.class);

    private final PaymentTransactionService paymentTransactionService;
    private final PaymentChannelStrategyRegistry strategies;

    ProviderCallbackRouteResolver(
            PaymentTransactionService paymentTransactionService,
            PaymentChannelStrategyRegistry strategies) {
        this.paymentTransactionService = paymentTransactionService;
        this.strategies = strategies;
    }

    /** 将格式、交易快照和策略解析结果映射为路由或明确的 HTTP 拒绝状态；系统查询失败与不存在分别记录。 */
    Resolution resolve(
            String transactionNo,
            PaymentOperation expectedOperation) {
        String reference = PaymentErrorSanitizer.transactionNo(transactionNo);
        LOGGER.info("event=payment.callback.routing.started operation={} transactionNo={}", expectedOperation, reference);
        if (!PaymentTransactionNumbers.isValidFormat(transactionNo)) {
            LOGGER.warn(
                    "event=payment.callback.routing.rejected operation={} transactionNo={} "
                            + "reason=TRANSACTION_NUMBER_INVALID httpStatus=400",
                    expectedOperation, reference);
            return Resolution.rejected(400);
        }
        PaymentTransactionBo transaction;
        try {
            LOGGER.debug("event=payment.callback.transaction.resolving operation={} transactionNo={}", expectedOperation, reference);
            transaction = paymentTransactionService.getByTransactionNo(transactionNo, false);
        } catch (RuntimeException exception) {
            LOGGER.error(
                    "event=payment.callback.routing.failed operation={} transactionNo={} phase=TRANSACTION_LOOKUP "
                            + "exception={} reason={} stack={}",
                    expectedOperation,
                    transactionNo,
                    exception.getClass().getSimpleName(),
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            return Resolution.rejected(500);
        }
        String rejection = rejectionReason(transactionNo, transaction, expectedOperation);
        if (rejection != null) {
            LOGGER.warn(
                    "event=payment.callback.routing.rejected operation={} transactionNo={} reason={} httpStatus=404",
                    expectedOperation, transactionNo, rejection);
            return Resolution.rejected(404);
        }
        try {
            LOGGER.debug("event=payment.callback.snapshot.validated operation={} transactionNo={} provider={} "
                    + "transactionId={}",
                    expectedOperation, reference, transaction.getProvider(), transaction.getId());
            PaymentChannelStrategy strategy = strategies.require(transaction.getProvider());
            LOGGER.debug("event=payment.callback.routing.resolved operation={} transactionNo={} provider={} strategy={}",
                    expectedOperation, reference, transaction.getProvider(), strategy.getClass().getSimpleName());
            return Resolution.resolved(transaction, strategy);
        } catch (RuntimeException exception) {
            LOGGER.error(
                    "event=payment.callback.routing.failed operation={} transactionNo={} provider={} "
                            + "phase=STRATEGY_RESOLVE exception={} reason={} stack={}",
                    expectedOperation,
                    transactionNo,
                    transaction.getProvider(),
                    exception.getClass().getSimpleName(),
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            return Resolution.rejected(500);
        }
    }

    private String rejectionReason(
            String transactionNo,
            PaymentTransactionBo transaction,
            PaymentOperation expectedOperation) {
        if (transaction == null) {
            return "TRANSACTION_NOT_FOUND";
        }
        if (transaction.getId() == null) {
            return "TRANSACTION_ID_MISSING";
        }
        if (transaction.getOperation() != expectedOperation) {
            return "OPERATION_MISMATCH";
        }
        if (transaction.getProvider() == null) {
            return "SNAPSHOT_PROVIDER_MISSING";
        }
        if (transaction.getAmount() == null) {
            return "SNAPSHOT_AMOUNT_MISSING";
        }
        if (!transactionNo.equals(transaction.getTransactionNo())) {
            return "TRANSACTION_NUMBER_MISMATCH";
        }
        if (StringUtils.isBlank(transaction.getMchId())) {
            return "SNAPSHOT_MCH_ID_MISSING";
        }
        if (StringUtils.isBlank(transaction.getSecret())) {
            return "SNAPSHOT_SECRET_MISSING";
        }
        return null;
    }

    /** 将回调路由到本地交易快照及协议实现的结果，或明确的 HTTP 拒绝状态。 */
    @Value
    static class Resolution {
        /** 路由成功时绑定的支付交易；拒绝时为 {@code null}。 */
        PaymentTransactionBo transaction;
        /** 路由成功时选定的 Provider 协议实现；拒绝时为 {@code null}。 */
        PaymentChannelStrategy strategy;
        /** 拒绝时拟返回的 HTTP 状态；成功解析时为零。 */
        int rejectionStatus;

        static Resolution resolved(
                PaymentTransactionBo transaction,
                PaymentChannelStrategy strategy) {
            return new Resolution(transaction, strategy, 0);
        }

        static Resolution rejected(int status) {
            return new Resolution(null, null, status);
        }

        boolean rejected() {
            return transaction == null;
        }
    }
}
