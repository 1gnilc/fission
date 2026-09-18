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

/** 一个支付交易下已接受的支付结果证据；重复投递复用已有记录，不重复应用余额影响。 */
@Data
@TableName("nv_payment_sub_transaction")
public class PaymentSubTransactionBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 支付子交易记录 ID。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 接受并应用该支付结果的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 所属平台支付交易号。 */
    private String transactionNo;
    /** 代收付款类型 INITIAL 或 REPEAT；代付为 {@code null}。 */
    private PaymentSubTransactionType paymentType;
    /** 已确认的支付业务结果；代收只记录成功，代付可记录成功或失败。 */
    private PaymentSubTransactionOutcome outcome;
    /** Provider 付款级标识，区别于父交易编号；管理员人工确认形成的记录为 {@code null}。 */
    private String paymentNo;
    /** 平台入账或代付金额，单位 NGN；代收逐笔 HALF_UP 到两位后可为零，代付为正整数。 */
    private BigDecimal amount;
    /** 原始支付结果金额，单位 NGN，正数且最多六位有效小数；重复和冲突判断比较此原始数值，代付还须为整数。 */
    private BigDecimal providerAmount;
}
