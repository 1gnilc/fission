package com.gnilc.fission.market.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** 客户购买收益产品后的订单及累计收益快照，本金不可转出。 */
@Data
@TableName("nv_customer_product_order")
public class ProductOrderBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 记录主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 框架保留的删除标记，正常记录为 0；成功购买的订单由业务长期保留，不提供删除流程。 */
    private Integer del;
    /** 记录创建时间，使用 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;
    /** 记录最近更新时间，使用 UTC 时间点；尚未更新时可为空。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;
    /** 收益产品订单的唯一业务编号。 */
    private String orderNo;
    /** 客户主键，与 RBAC 用户主键不同。 */
    private Long customerId;
    /** 收益产品主键。 */
    private Long productId;
    /** 订单购买生效时间，使用 UTC 时间点。 */
    private Instant startTime;
    /** 订单到期的 UTC 时间点，按购买时工作时区的购买日加连续自然日周期后取当地零点；到达该时刻即不可领取收益。 */
    private Instant endTime;
    /** 该订单已成功领取工作收益的次数；不等于已经过的自然日数。 */
    private Integer completedDays;
    /** 购买时锁定的订单本金，单位为 NGN、两位小数，不属于可转出的收益余额。 */
    private BigDecimal amount;
    /** 订单累计已产生收益，单位为 NGN、两位小数，不因收益转出减少。 */
    private BigDecimal earnedAmount;
    /** 尚未转入客户可用余额的收益，单位为 NGN、两位小数，不包含订单本金。 */
    private BigDecimal earningBalance;
    /** 最近一次领取的工作收益，单位为 NGN、两位小数；未领取时为零。 */
    private BigDecimal lastEarning;
    /** 最近一次领取收益的工作日期，按当次工作配置时区确定；未领取时为空。 */
    private LocalDate lastEarningDate;
}
