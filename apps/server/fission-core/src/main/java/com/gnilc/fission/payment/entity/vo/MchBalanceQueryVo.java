package com.gnilc.fission.payment.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

/** Mch Balance Query 输出；Provider 未提供的 Total/Frozen 值为 null。 */
@Value
public class MchBalanceQueryVo {
    @FormatBigDecimal
    BigDecimal totalAmount;
    @FormatBigDecimal
    BigDecimal frozenAmount;
    @FormatBigDecimal
    BigDecimal availableAmount;
    Instant queriedAt;
}
