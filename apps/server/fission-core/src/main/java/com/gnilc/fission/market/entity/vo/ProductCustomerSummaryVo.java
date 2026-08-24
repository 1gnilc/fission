package com.gnilc.fission.market.entity.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class ProductCustomerSummaryVo {
    private Long productId;
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal earningBalance;
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal yesterdayEarnings;
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal earnedAmount;
    private Long activeOrderId;
    private Boolean workCompletedToday;
    private List<ProductOrderBalanceVo> withdrawableOrders;
}
