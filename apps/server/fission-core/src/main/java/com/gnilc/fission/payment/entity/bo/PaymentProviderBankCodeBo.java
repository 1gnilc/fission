package com.gnilc.fission.payment.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** 一个银行在一个 Provider 下的路由代码持久化记录。 */
@Data
@TableName("nv_payment_provider_bank_code")
public class PaymentProviderBankCodeBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 银行路由映射记录 ID。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 记录创建的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 记录最近更新的 UTC 时间点；尚未更新时可为 {@code null}。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;

    /** 拥有该路由代码的支付银行 ID。 */
    private Long paymentBankId;
    /** 该路由代码所属 Provider。 */
    private PaymentProvider provider;
    /** 在该 Provider 范围内唯一的银行路由代码，不是银行展示名称或支付通道代码。 */
    private String bankCode;
}
