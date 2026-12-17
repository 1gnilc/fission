package com.gnilc.fission.cashbonus.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class CashBonusEstimateVo {
    private int eligibleCustomerCount;
    @FormatBigDecimal
    private BigDecimal estimatedAmount;
}
