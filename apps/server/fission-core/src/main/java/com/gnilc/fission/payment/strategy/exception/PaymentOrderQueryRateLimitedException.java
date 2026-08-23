package com.gnilc.fission.payment.strategy.exception;

import com.gnilc.fission.payment.strategy.PaymentChannelStrategyContractException;
import lombok.Getter;

import java.time.Duration;

/** 同一 Payment Transaction 尚处于人工订单查询限频窗口。 */
@Getter
public final class PaymentOrderQueryRateLimitedException
        extends PaymentQueryException {
    private final Duration retryAfter;

    public PaymentOrderQueryRateLimitedException(Duration retryAfter) {
        super("PAYMENT_ORDER_QUERY_RATE_LIMITED", null);
        if (retryAfter == null
                || retryAfter.isZero()
                || retryAfter.isNegative()) {
            throw new PaymentChannelStrategyContractException(
                    "Order Query retryAfter must be positive");
        }
        this.retryAfter = retryAfter;
    }
}
