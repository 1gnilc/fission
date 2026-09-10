package com.gnilc.fission.market.entity.dto;

import com.gnilc.fission.market.entity.enums.ProductStatus;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductDto {
    private Long id;
    private Long categoryId;
    private String name;
    private String imageObjectKey;
    private Integer periodDays;
    private BigDecimal amount;
    private BigDecimal dailyEarningRate;
    private Integer level;
    private ProductStatus status;
}
