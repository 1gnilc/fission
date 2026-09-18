package com.gnilc.fission.payment.strategy.collection;

import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

/** 查询代收订单的请求，组合交易快照事实和当前查询配置。 */
@Value
public class CollectionOrderQueryRequest {
    /** 当前查询配置；未配置该查询能力时可为 {@code null}，由协议实现报告不支持。 */
    PaymentQueryConfig config;
    /** 待查询交易的平台支付交易号。 */
    String transactionNo;
    /** 本地交易创建时的发起金额快照，单位 NGN，用于验证查询返回的订单事实。 */
    BigDecimal amount;
    /** 本地交易冻结的发起 UTC 时间点，用于协议订单绑定。 */
    Instant initiatedAt;
    /** 本地已绑定的 Provider 父交易编号；尚未取得时可为 {@code null}。 */
    String providerTransactionNo;
}
