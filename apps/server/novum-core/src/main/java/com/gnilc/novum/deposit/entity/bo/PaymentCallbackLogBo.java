package com.gnilc.novum.deposit.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.novum.deposit.entity.enums.PaymentCallbackResult;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** 不可变 Payment Callback Log 持久化记录。 */
@Data
@TableName("nv_payment_callback_log")
public class PaymentCallbackLogBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    private Long paymentTransactionId;
    private String txnId;
    private String rawBody;
    private PaymentCallbackResult result;
    private String message;
    private String clientIp;
    private Integer httpStatus;
    private Boolean truncated;
}
