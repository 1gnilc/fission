package com.gnilc.fission.market.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class ProductCustomerSummaryVo {
    private Long productId;
    @FormatBigDecimal
    private BigDecimal earningBalance;
    @FormatBigDecimal
    private BigDecimal yesterdayEarnings;
    @FormatBigDecimal
    private BigDecimal earnedAmount;
    private Integer activeOrderCount;
    private Boolean workCompletedToday;
    private List<ProductOrderBalanceVo> withdrawableOrders;
}
