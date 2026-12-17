package com.gnilc.fission.cashbonus.entity.bo;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class CashBonusRewardBo {
    private Long id;
    private Long customerId;
    private BigDecimal amount;
}
