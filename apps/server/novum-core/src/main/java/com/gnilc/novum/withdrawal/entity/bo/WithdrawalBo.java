package com.gnilc.novum.withdrawal.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Data;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/** Customer Withdrawal 及不可变 Bank Account snapshot。 */
@Data
@TableName("nv_withdrawal")
public class WithdrawalBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;
    private Long customerId;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String accountHolder;

    @ToString.Exclude
    private String accountNumber;
    private String bankCode;
    private String bankName;
    private BigDecimal amount;
    private BigDecimal fee;
    private BigDecimal netAmount;
    private WithdrawalStatus status;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Instant reviewTime;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Instant paidTime;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String rejectionReason;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String errorMsg;
}
