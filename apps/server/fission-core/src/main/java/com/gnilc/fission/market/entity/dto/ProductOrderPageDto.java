package com.gnilc.fission.market.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 当前客户产品订单分页查询的可选筛选条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ProductOrderPageDto extends PageParams {
    /** 精确匹配的产品主键；null 表示不筛选，始终仅查询当前客户的订单。 */
    private Long productId;
}
