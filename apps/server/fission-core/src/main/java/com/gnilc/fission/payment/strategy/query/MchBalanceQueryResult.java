package com.gnilc.fission.payment.strategy.query;

import lombok.Value;

import java.math.BigDecimal;

/** 通过协议校验及商户绑定后的余额事实，未提供的总额和冻结额保持为空。 */
@Value
public class MchBalanceQueryResult {
    /** Provider 报告的商户总余额，单位 NGN，保留最多六位有效小数；未提供时为 {@code null}。 */
    BigDecimal totalAmount;
    /** Provider 报告的商户冻结余额，单位 NGN，保留最多六位有效小数；未提供时为 {@code null}。 */
    BigDecimal frozenAmount;
    /** Provider 报告的商户可用余额，单位 NGN，非负且最多六位有效小数，成功结果中非空。 */
    BigDecimal availableAmount;
}
