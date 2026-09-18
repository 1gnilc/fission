package com.gnilc.fission.deposit.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/** 客户充值请求的持久化记录；本金和赠金保留创建时快照，实收金额按已应用付款累计。 */
@Data
@TableName("nv_deposit")
public class DepositBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 充值记录 ID。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 记录创建的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 记录最近更新的 UTC 时间点；尚未更新时可为 {@code null}。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;

    /** 所属客户 ID。 */
    private Long customerId;
    /** 充值目标本金快照，单位 NGN、两位小数；作为赠金门槛，不限制实际收款总额。 */
    private BigDecimal principal;
    /** 创建充值时冻结的赠金，单位 NGN、两位小数；累计入账首次达到本金时发放一次。 */
    private BigDecimal gift;
    /** 累计已应用的代收入账金额，单位 NGN、两位小数，不含赠金。 */
    private BigDecimal paidAmount;
    /** 充值业务状态；首次成功付款即可标为已支付，不以达到目标本金为前提。 */
    private DepositStatus status;
    /** 首次成功代收结果应用的 UTC 时间点；尚未成功时为 {@code null}。 */
    private Instant paidTime;
}
