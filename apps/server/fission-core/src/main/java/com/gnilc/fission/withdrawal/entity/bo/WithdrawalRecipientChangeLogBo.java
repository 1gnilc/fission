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

@Data
@TableName("nv_withdrawal_recipient_change_log")
public class WithdrawalRecipientChangeLogBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;
    private Long withdrawalId;
    private Long customerId;
    private Long adminId;
    private String reason;
    private Long beforePaymentBankId;
    private String beforeBankName;
    private String beforeAccountHolder;
    private String beforeDialCode;
    @ToString.Exclude
    private String beforePhone;
    @ToString.Exclude
    private String beforeAccountNumber;
    private Long afterPaymentBankId;
    private String afterBankName;
    private String afterAccountHolder;
    private String afterDialCode;
    @ToString.Exclude
    private String afterPhone;
    @ToString.Exclude
    private String afterAccountNumber;
}
