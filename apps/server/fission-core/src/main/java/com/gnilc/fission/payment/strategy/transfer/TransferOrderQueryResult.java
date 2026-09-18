package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

import java.math.BigDecimal;

/** 通过协议校验及订单绑定后的代付查询事实，不自动推进提现状态。 */
@Value
public class TransferOrderQueryResult {
    /** 经协议校验归一化的 Provider 代付订单状态。 */
    TransferOrderStatus status;
    /** 通过订单绑定校验的 Provider 父交易编号。 */
    String providerTransactionNo;
    /** Provider 报告并与交易绑定校验的代付金额，单位 NGN，正整数。 */
    BigDecimal transferAmount;
}
