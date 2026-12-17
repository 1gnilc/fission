package com.gnilc.fission.cashbonus.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CashBonusOfferVo {
    private boolean enabled;
    @FormatBigDecimal
    private BigDecimal rewardAmount;
    private String currency = "NGN";
}
