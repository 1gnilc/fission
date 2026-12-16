package com.gnilc.fission.market.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import com.gnilc.fission.market.entity.enums.ProductStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
public class ProductVo {
    private Long id;
    private Long categoryId;
    private String categoryName;
    private String categoryCode;
    private String name;
    private String image;
    @ObjectKeyToUrl("image")
    private String imageUrl;
    private Integer periodDays;
    @FormatBigDecimal
    private BigDecimal amount;
    private Integer priority;
    private Integer maxActiveOrders;
    private ProductStatus status;
    private Instant createTime;
    private Instant updateTime;
}
