package com.gnilc.fission.market.entity.dto;

import com.gnilc.fission.market.entity.enums.ProductStatus;
import lombok.Data;

import java.math.BigDecimal;

/** 收益产品创建或完整更新输入。 */
@Data
public class ProductDto {
    /** 更新时必填的产品主键，创建时不使用。 */
    private Long id;
    /** 产品所属分类主键，创建后不可修改。 */
    private Long categoryId;
    /** 产品展示名称，必填、至多 100 个字符，首尾不得为空白且不含控制字符。 */
    private String name;
    /** 必填的已就绪托管图片对象键。 */
    private String imageObjectKey;
    /** 产品持续的连续自然日数，范围 1 至 3650；非工作日仍计入期限，有成功订单后不可修改。 */
    private Integer periodDays;
    /** 购买该产品所需的本金，单位为 NGN、最多两位小数，范围 0.01 至 9999999999.99；有成功订单后不可修改。 */
    private BigDecimal amount;
    /** 产品默认日收益率，按订单本金计算，单位为百分比、最多两位小数，范围 0.01 至 100.00；客户覆盖值优先，有成功订单后不可修改。 */
    private BigDecimal dailyEarningRate;
    /** 分类内的产品等级，取 1 至 255，与推荐层级和推荐档位不同；创建后不可修改。 */
    private Integer level;
    /** 产品是否允许新购买：ENABLED 为启用，DISABLED 为停用，不影响已有订单领取或转出收益。 */
    private ProductStatus status;
}
