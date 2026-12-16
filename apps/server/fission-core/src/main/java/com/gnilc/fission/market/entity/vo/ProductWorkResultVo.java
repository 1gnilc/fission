package com.gnilc.fission.market.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductWorkResultVo {
    private int completedOrderCount;
    @FormatBigDecimal
    private BigDecimal totalEarnings;
}
