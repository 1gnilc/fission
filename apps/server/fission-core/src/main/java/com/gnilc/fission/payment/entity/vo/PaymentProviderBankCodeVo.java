package com.gnilc.fission.payment.entity.vo;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

/** 银行在一个 Provider 下的路由代码输出。 */
@Data
public class PaymentProviderBankCodeVo {
    /** 该路由代码所属 Provider。 */
    private PaymentProvider provider;
    /** 在该 Provider 范围内唯一的银行路由代码，不是银行展示名称或支付通道代码。 */
    private String bankCode;
}
