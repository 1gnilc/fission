package com.gnilc.fission.market.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
public class ProductPurchaseVo extends ProductOrderVo {
    private Integer previousVipLevel;
    private Integer vipLevel;
    @FormatBigDecimal
    private BigDecimal vipExperience;
    @FormatBigDecimal
    private BigDecimal earnedExperience;
}
