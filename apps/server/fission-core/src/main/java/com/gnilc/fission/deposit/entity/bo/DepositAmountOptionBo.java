package com.gnilc.fission.deposit.entity.bo;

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

/** 可供客户选择的充值金额与赠金配置；创建充值时将金额和赠金复制为业务快照。 */
@Data
@TableName("nv_deposit_amount_option")
public class DepositAmountOptionBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 充值金额选项 ID。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 记录创建的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 记录最近更新的 UTC 时间点；尚未更新时可为 {@code null}。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;

    /** 可选充值本金，单位 NGN，正数且最多两位有效小数。 */
    private BigDecimal amount;

    /** 该金额选项对应的赠金，单位 NGN，非负且最多两位有效小数。 */
    private BigDecimal gift;
}
