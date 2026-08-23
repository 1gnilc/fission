package com.gnilc.fission.payment.strategy;

import lombok.Value;

import java.math.BigDecimal;

/** 验签并绑定成功后的 Provider Mch 余额事实。 */
@Value
public class MchBalanceQueryResult {
    BigDecimal totalAmount;
    BigDecimal frozenAmount;
    BigDecimal availableAmount;
}
