package com.gnilc.fission.payment.strategy.query;

import lombok.Value;

import java.time.Duration;

/** 一次订单查询限频竞争的不可变结果。 */
@Value
public class QueryRateLimitDecision {
    boolean allowed;
    Duration remaining;

    public static QueryRateLimitDecision allowed() {
        return new QueryRateLimitDecision(true, null);
    }

    public static QueryRateLimitDecision denied(Duration remaining) {
        return new QueryRateLimitDecision(false, remaining);
    }
}
