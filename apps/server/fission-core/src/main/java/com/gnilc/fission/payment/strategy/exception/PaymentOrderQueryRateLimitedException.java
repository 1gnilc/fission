package com.gnilc.fission.payment.strategy.exception;

import lombok.Getter;

import java.time.Duration;

/** 同一支付交易仍处于人工订单查询限频窗口，当前调用未取得外呼许可。 */
@Getter
public final class PaymentOrderQueryRateLimitedException
        extends PaymentQueryException {
    /** 距离可重试的剩余正时长，不得为零、负数或 {@code null}。 */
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
