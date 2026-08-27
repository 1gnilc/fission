package com.gnilc.fission.payment.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import lombok.Data;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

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

    private PaymentTransactionType type;
    private Long refId;
    private PaymentOperation operation;
    private String transactionNo;
    private PaymentTransactionStatus status;
    private BigDecimal amount;
    private Instant initiatedAt;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String providerTransactionNo;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String checkoutUrl;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String collectionRedirectUrl;

    private String callbackUrl;
    private Long paymentChannelId;
    private String channelTitle;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String appId;
    private String providerBankCode;
    private String mchId;
    private String endpoint;

    @ToString.Exclude
    private String secret;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private PaymentCompletionSource completionSource;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long completionAdminId;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Instant completionTime;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String completionReason;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String errorMsg;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @ToString.Exclude
    private String requestData;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @ToString.Exclude
    private String responseData;
}
