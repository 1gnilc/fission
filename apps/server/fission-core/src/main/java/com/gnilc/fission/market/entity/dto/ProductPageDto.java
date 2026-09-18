package com.gnilc.fission.market.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.market.entity.enums.ProductStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 后台收益产品分页查询的可选筛选条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ProductPageDto extends PageParams {
    /** 精确匹配的分类主键；null 表示不筛选。 */
    private Long categoryId;
    /** 模糊匹配的产品名称；空白值不参与筛选。 */
    private String name;
    /** 精确匹配的产品启用状态；null 表示不筛选。 */
    private ProductStatus status;
}
