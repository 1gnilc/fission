package com.gnilc.fission.payment.callback;

import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.utils.IdUtils;
import lombok.Value;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
final class ProviderCallbackRouteResolver {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            ProviderCallbackRouteResolver.class);

    private final PaymentTransactionService paymentTransactionService;
    private final PaymentChannelStrategyRegistry paymentChannelStrategyRegistry;

    ProviderCallbackRouteResolver(
            PaymentTransactionService paymentTransactionService,
            PaymentChannelStrategyRegistry paymentChannelStrategyRegistry) {
        this.paymentTransactionService = paymentTransactionService;
        this.paymentChannelStrategyRegistry = paymentChannelStrategyRegistry;
    }

    Resolution resolve(
            String transactionNo,
            PaymentOperation expectedOperation) {
        if (!IdUtils.isValidTransactionNo(transactionNo)) {
            LOGGER.warn(
                    "Provider callback rejected before routing: operation={}, reason=invalid transaction number",
                    expectedOperation);
            return Resolution.rejected(400);
        }
        PaymentTransactionBo transaction;
        try {
            transaction = paymentTransactionService.getByTransactionNo(transactionNo, false);
        } catch (RuntimeException exception) {
            LOGGER.error(
                    "Provider callback transaction resolution failed: operation={}, transactionNo={}, exception={}, reason={}",
                    expectedOperation,
                    transactionNo,
                    exception.getClass().getSimpleName(),
                    PaymentErrorSanitizer.sanitize(
                            exception.getMessage(), "transaction resolution failed"));
            return Resolution.rejected(500);
        }
        if (!isExecutable(transactionNo, transaction, expectedOperation)) {
            LOGGER.warn(
                    "Provider callback rejected before routing: operation={}, transactionNo={}, reason=transaction unavailable or operation snapshot mismatch",
                    expectedOperation,
                    transactionNo);
            return Resolution.rejected(404);
        }
        try {
            return Resolution.resolved(
                    transaction,
                    paymentChannelStrategyRegistry.require(transaction.getProvider()));
        } catch (RuntimeException exception) {
            LOGGER.error(
                    "Provider callback Strategy resolution failed: operation={}, transactionNo={}, provider={}, exception={}, reason={}",
                    expectedOperation,
                    transactionNo,
                    transaction.getProvider(),
                    exception.getClass().getSimpleName(),
                    PaymentErrorSanitizer.sanitize(
                            exception.getMessage(), "Strategy resolution failed"));
            return Resolution.rejected(500);
        }
    }

    private boolean isExecutable(
            String transactionNo,
            PaymentTransactionBo transaction,
            PaymentOperation expectedOperation) {
        return transaction != null
                && transaction.getId() != null
                && transaction.getOperation() == expectedOperation
                && transaction.getProvider() != null
                && transaction.getAmount() != null
                && transactionNo.equals(transaction.getTransactionNo())
                && StringUtils.isNoneBlank(
                        transaction.getMchId(), transaction.getSecret());
    }

    @Value
    static class Resolution {
        PaymentTransactionBo transaction;
        PaymentChannelStrategy strategy;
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
