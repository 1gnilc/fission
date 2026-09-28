package com.gnilc.fission.lottery.entity.vo;

import lombok.Data;
import com.gnilc.common.jackson.FormatBigDecimal;
import java.math.BigDecimal;

@Data
public class LotteryPrizeVo {
    private Integer tier;
    private Integer slotCount;
    @FormatBigDecimal
    private BigDecimal amount;
}
