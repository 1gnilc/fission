package com.gnilc.fission.payment.strategy.query;

/** 跨实例限制同一 Payment Transaction 的人工订单查询频率。 */
public interface PaymentOrderQueryRateLimiter {
    /** 原子占用查询窗口，并返回是否允许及剩余等待时间。 */
    QueryRateLimitDecision acquire(String transactionNo);
}
