package com.gnilc.fission.lottery.entity.vo;

import lombok.Data;
import java.math.BigDecimal;
import com.gnilc.common.jackson.FormatBigDecimal;

@Data
public class LotteryPublicWinnerVo {
    private Integer tier;
    private String number;
    private String phone;
    @FormatBigDecimal
    private BigDecimal amount;
}
