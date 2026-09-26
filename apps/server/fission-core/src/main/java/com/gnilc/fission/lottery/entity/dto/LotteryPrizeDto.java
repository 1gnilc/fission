package com.gnilc.fission.lottery.entity.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class LotteryPrizeDto {
    private Integer tier;
    private Integer slotCount;
    private BigDecimal amount;
}
