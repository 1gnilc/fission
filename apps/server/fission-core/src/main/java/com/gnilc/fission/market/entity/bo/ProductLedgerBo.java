package com.gnilc.fission.market.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.market.entity.enums.ProductLedgerType;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** 订单本金转入、工作收益和收益转出的持久化证据，与客户余额流水不同。 */
@Data
@TableName("nv_customer_product_ledger")
public class ProductLedgerBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 记录主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 框架保留的删除标记，正常记录为 0；产品流水业务只追加、不删除。 */
    private Integer del;
    /** 记录创建时间，使用 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;
    /** 框架保留的更新时间字段；产品流水业务只追加，正常记录为空，不表示数据库禁止修改。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;
    /** 客户收益产品订单主键。 */
    private Long orderId;
    /** 收益产品订单的唯一业务编号。 */
    private String orderNo;
    /** 客户主键，与 RBAC 用户主键不同。 */
    private Long customerId;
    /** 收益产品主键。 */
    private Long productId;
    /** 记录流水时的产品等级，与推荐层级不同。 */
    private Integer level;
    /** 订单资金事件类型：本金转入、工作收益或收益转出。 */
    private ProductLedgerType type;
    /** 该事件的正数金额，单位为 NGN、两位小数；资金方向由流水类型表达，不使用负号。 */
    private BigDecimal amount;
    /** 收益所属的工作配置时区日历日；仅工作收益流水有值，本金转入和收益转出时为空。 */
    private LocalDate workDate;
}
