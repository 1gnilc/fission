package com.gnilc.fission.market.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ProductOrderPageDto extends PageParams {
    private Long productId;
}
