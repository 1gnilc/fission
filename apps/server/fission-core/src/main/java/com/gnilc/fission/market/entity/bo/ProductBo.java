package com.gnilc.fission.market.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.market.entity.enums.ProductStatus;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/** 收益产品的持久化配置，已被购买后的金额、周期和日收益率不可修改。 */
@Data
@TableName("nv_product")
public class ProductBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 记录主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 框架保留的删除标记，正常记录为 0；市场管理的删除路径直接物理删除符合条件的记录。 */
    private Integer del;
    /** 记录创建时间，使用 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;
    /** 记录最近更新时间，使用 UTC 时间点；尚未更新时可为空。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;
    /** 产品所属分类主键，创建后不可修改。 */
    private Long categoryId;
    /** 收益产品展示名称。 */
    private String name;
    /** 托管图片的稳定对象键，业务记录不存储展示 URL。 */
    @TableField("image")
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
