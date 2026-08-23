package com.gnilc.fission.market.entity.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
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
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal amount;
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal earnedAmount;
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal earningBalance;
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal lastEarning;
    private LocalDate lastEarningDate;
    private ProductOrderStatus status;
    private ProductVo product;
    private Instant createTime;
}
