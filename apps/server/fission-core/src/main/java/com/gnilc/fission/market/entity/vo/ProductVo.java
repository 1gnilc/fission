package com.gnilc.fission.market.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import com.gnilc.fission.market.entity.enums.ProductStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 收益产品及其当前分类的展示信息。 */
@Data
public class ProductVo {
    /** 记录主键。 */
    private Long id;
    /** 产品所属分类主键，创建后不可修改。 */
    private Long categoryId;
    /** 产品分类的当前名称。 */
    private String categoryName;
    /** 产品分类的固定业务编码。 */
    private String categoryCode;
    /** 收益产品展示名称。 */
    private String name;
    /** 托管图片的稳定对象键，业务记录不存储展示 URL。 */
    private String imageObjectKey;
    /** 由图片对象键派生的可访问地址。 */
    @ObjectKeyToUrl("imageObjectKey")
    private String imageUrl;
    /** 产品持续的连续自然日数，范围 1 至 3650；非工作日仍计入期限，有成功订单后不可修改。 */
    private Integer periodDays;
    /** 购买该产品所需的本金，单位为 NGN、最多两位小数，范围 0.01 至 9999999999.99；有成功订单后不可修改。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal amount;
    /** 产品默认日收益率，按订单本金计算，单位为百分比、最多两位小数，范围 0.01 至 100.00；客户覆盖值优先，有成功订单后不可修改。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal dailyEarningRate;
    /** 分类内的产品等级，取 1 至 255，与推荐层级和推荐档位不同；创建后不可修改。 */
    private Integer level;
    /** 产品是否允许新购买：ENABLED 为启用，DISABLED 为停用，不影响已有订单领取或转出收益。 */
    private ProductStatus status;
    /** 记录创建时间，使用 UTC 时间点。 */
    private Instant createTime;
    /** 记录最近更新时间，使用 UTC 时间点；尚未更新时可为空。 */
    private Instant updateTime;
}
