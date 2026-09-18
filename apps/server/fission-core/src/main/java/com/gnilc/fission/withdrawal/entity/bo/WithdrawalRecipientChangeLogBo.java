package com.gnilc.fission.withdrawal.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** 每次被接受的提现收款人变更证据；即使新旧值相同也保留操作与前后值。 */
@Data
@TableName("nv_withdrawal_recipient_change_log")
public class WithdrawalRecipientChangeLogBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 收款人变更证据 ID。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 执行收款人变更的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;
    /** 被修改收款人的提现记录 ID。 */
    private Long withdrawalId;
    /** 提现所属客户 ID。 */
    private Long customerId;
    /** 执行变更的管理员对应的 RBAC 用户主键（{@code az_user.id}）。 */
    private Long adminId;
    /** 可选的变更原因；未提供或仅空白时为 {@code null}。 */
    private String reason;
    /** 变更前支付银行 ID。 */
    private Long beforePaymentBankId;
    /** 变更前银行名称。 */
    private String beforeBankName;
    /** 变更前收款户名。 */
    private String beforeAccountHolder;
    /** 变更前完整收款账号。 */
    @ToString.Exclude
    private String beforeAccountNumber;
    /** 变更后支付银行 ID。 */
    private Long afterPaymentBankId;
    /** 变更后银行名称。 */
    private String afterBankName;
    /** 变更后收款户名。 */
    private String afterAccountHolder;
    /** 变更后完整收款账号。 */
    @ToString.Exclude
    private String afterAccountNumber;
}
