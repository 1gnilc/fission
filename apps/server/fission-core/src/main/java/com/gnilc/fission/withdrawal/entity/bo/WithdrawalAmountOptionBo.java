package com.gnilc.fission.withdrawal.entity.bo;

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

/** 客户可选的预定义整数提现金额。 */
@Data
@TableName("nv_withdrawal_amount_option")
public class WithdrawalAmountOptionBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 提现金额选项 ID。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 记录创建的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;
    /** 记录最近更新的 UTC 时间点；尚未更新时可为 {@code null}。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;
    /** 预定义提现金额，单位 NGN，正整数；创建或更新时必须位于当前提现范围。 */
    private BigDecimal amount;
}
