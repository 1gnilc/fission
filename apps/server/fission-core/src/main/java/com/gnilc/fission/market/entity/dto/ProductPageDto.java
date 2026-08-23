package com.gnilc.fission.market.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.market.entity.enums.ProductStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ProductPageDto extends PageParams {
    private Long categoryId;
    private String name;
    private ProductStatus status;
}
