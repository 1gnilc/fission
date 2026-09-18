package com.gnilc.fission.payment.strategy.query;

import lombok.Value;

import java.time.Duration;

/** 同一支付交易订单查询限频窗口的竞争结果。 */
@Value
public class QueryRateLimitDecision {
    /** 是否已取得本次订单查询许可。 */
    boolean allowed;
    /** 被限频时距离窗口失效的正时长；已允许时为 {@code null}。 */
    Duration remaining;

    public static QueryRateLimitDecision allowed() {
        return new QueryRateLimitDecision(true, null);
    }

    public static QueryRateLimitDecision denied(Duration remaining) {
        return new QueryRateLimitDecision(false, remaining);
    }
}
