package com.gnilc.fission.lottery.entity.vo;

import lombok.Data;
import java.math.BigDecimal;
import com.gnilc.common.jackson.FormatBigDecimal;

@Data
public class LotteryWinnerVo {
    private Long id;
    private Integer tier;
    private String number;
    private Long customerId;
    private String dialCode;
    private String phone;
    @FormatBigDecimal
    private BigDecimal amount;
}
