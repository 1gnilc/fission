package com.gnilc.fission.payment.strategy.collection;

import lombok.Value;

import java.math.BigDecimal;

/** 通过协议校验及订单绑定后的代收查询事实，不自动应用入账。 */
@Value
public class CollectionOrderQueryResult {
    /** 经协议校验归一化的 Provider 代收订单状态。 */
    CollectionOrderStatus status;
    /** 通过订单绑定校验的 Provider 父交易编号。 */
    String providerTransactionNo;
    /** 查询展示的原始订单金额，单位 NGN；MCH-MD5 取 Provider 原始订单金额，SHPay 取本地发起金额快照，不是累计平台入账金额。 */
    BigDecimal originalAmount;
    /** Provider 查询报告的已付金额，单位 NGN，保留外部精度；查询本身不触发入账。 */
    BigDecimal paidAmount;
}
