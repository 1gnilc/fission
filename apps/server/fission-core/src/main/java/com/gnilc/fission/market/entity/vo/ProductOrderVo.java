package com.gnilc.fission.market.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.market.entity.enums.ProductOrderStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Data
public class ProductOrderVo {
    private Long id;
    private String orderNo;
    private Instant startTime;
    private Instant endTime;
    private Integer completedDays;
    @FormatBigDecimal
    private BigDecimal amount;
    @FormatBigDecimal
    private BigDecimal earnedAmount;
    @FormatBigDecimal
    private BigDecimal earningBalance;
    @FormatBigDecimal
    private BigDecimal lastEarning;
    private LocalDate lastEarningDate;
    private ProductOrderStatus status;
    private ProductVo product;
    private Instant createTime;
}
