package com.gnilc.novum.deposit.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.novum.deposit.entity.enums.DepositCompletionSource;
import com.gnilc.novum.deposit.entity.enums.PaymentTransactionStatus;
import lombok.Data;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** Provider-facing Payment Transaction。 */
@Data
@TableName("nv_payment_transaction")
public class PaymentTransactionBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;

    private Long depositId;
    private String txnId;
    private Long channelId;
    private PaymentTransactionStatus status;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String payUrl;

    private String redirectUrl;
    private String callbackUrl;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private DepositCompletionSource source;

    private String channelTitle;
    private String channelName;
    private String gateway;
    private String code;

    @ToString.Exclude
    private String secret;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Instant completionTime;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String adminReason;
}
