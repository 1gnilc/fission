package com.gnilc.fission.payment.strategy.query;

import lombok.Value;

/** 使用当前支付通道配置查询 Mch 余额的请求。 */
@Value
public class MchBalanceQueryRequest {
    PaymentQueryConfig config;
}
