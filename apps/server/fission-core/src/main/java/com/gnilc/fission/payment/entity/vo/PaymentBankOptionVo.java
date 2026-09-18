package com.gnilc.fission.payment.entity.vo;

import lombok.Data;

/** 客户选择已启用银行时使用的身份摘要。 */
@Data
public class PaymentBankOptionVo {
    /** 支付银行 ID，独立于各 Provider 的银行路由代码。 */
    private Long id;
    /** 银行展示名称，校验后保留原值。 */
    private String name;
}
