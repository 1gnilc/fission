package com.gnilc.fission.market.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductOrderBalanceVo {
    private Long orderId;
    private String orderNo;
    @FormatBigDecimal
    private BigDecimal earningBalance;
}
