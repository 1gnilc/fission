package com.gnilc.fission.payment.strategy.query;

import lombok.Value;

import java.math.BigDecimal;

/**
 * 验签并绑定成功后的 Provider Mch 余额事实。
 *
 * <p>Total Amount 和 Frozen Amount 在 Provider 未提供对应事实时为
 * {@code null}；Available Amount 始终非空。</p>
 */
@Value
public class MchBalanceQueryResult {
    BigDecimal totalAmount;
    BigDecimal frozenAmount;
    BigDecimal availableAmount;
}
