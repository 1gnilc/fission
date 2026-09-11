package com.gnilc.fission.payment.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/** Immutable accepted payment beneath one Payment Transaction. */
@Data
@TableName("nv_payment_sub_transaction")
public class PaymentSubTransactionBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    private String transactionNo;
    private PaymentSubTransactionType paymentType;
    private PaymentSubTransactionOutcome outcome;
    private String paymentNo;
    private BigDecimal amount;
    private BigDecimal providerAmount;
}
