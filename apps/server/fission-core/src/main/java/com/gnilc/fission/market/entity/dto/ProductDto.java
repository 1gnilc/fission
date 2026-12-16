package com.gnilc.fission.market.entity.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.gnilc.fission.market.entity.enums.ProductStatus;
import com.gnilc.fission.utils.ExactIntegerConverter;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductDto {
    private Long id;
    private Long categoryId;
    private String name;
    private String image;
    private Integer periodDays;
    private BigDecimal amount;
    private BigDecimal dailyEarningRate;
    @JsonDeserialize(converter = ExactIntegerConverter.class)
    private Integer priority = 0;
    @JsonDeserialize(converter = ExactIntegerConverter.class)
    private Integer maxActiveOrders = 1;
    private ProductStatus status;
}
