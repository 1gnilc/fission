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

/** 客户保存的唯一提现银行账户；客户仅能首次绑定，管理员可替换，不保存支付密码。 */
@Data
@TableName("nv_withdrawal_account")
public class WithdrawalAccountBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 提现账户记录 ID。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 记录创建的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;
    /** 记录最近更新的 UTC 时间点；尚未更新时可为 {@code null}。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;
    /** 唯一绑定此提现账户的客户 ID。 */
    private Long customerId;
    /** 关联的支付银行 ID。 */
    private Long paymentBankId;
    /** 收款账户户名，校验通过后按原值保存。 */
    private String accountHolder;

    /** 完整收款账号；与支付银行 ID 共同构成唯一账户身份。 */
    @ToString.Exclude
    private String accountNumber;
}
