package com.gnilc.fission.market.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.market.entity.enums.ProductLedgerType;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 当前客户产品流水分页查询的可选筛选条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ProductLedgerPageDto extends PageParams {
    /** 精确匹配的产品主键；null 表示不筛选。 */
    private Long productId;
    /** 精确匹配的订单主键；null 表示不筛选。 */
    private Long orderId;
    /** 精确匹配的产品流水类型；null 表示不筛选。 */
    private ProductLedgerType type;
}
