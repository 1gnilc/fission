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

/** Customer Withdrawal Account，不包含支付密码。 */
@Data
@TableName("nv_withdrawal_account")
public class WithdrawalAccountBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;
    private Long customerId;
    private Long paymentBankId;
    private String accountHolder;
    private String dialCode;
    @ToString.Exclude
    private String phone;

    @ToString.Exclude
    private String accountNumber;
}
