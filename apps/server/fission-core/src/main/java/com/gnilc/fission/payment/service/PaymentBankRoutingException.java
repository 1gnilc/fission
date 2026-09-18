package com.gnilc.fission.payment.service;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;

/** 调用方请求了该银行未配置的 Provider 路由，表示前置兼容性检查未满足。 */
public class PaymentBankRoutingException extends IllegalStateException {
    /** 缺少所需路由的支付银行 ID。 */
    private final Long paymentBankId;
    /** 调用方要求使用的 Provider。 */
    private final PaymentProvider provider;

    public PaymentBankRoutingException(
            Long paymentBankId, PaymentProvider provider) {
        super("Payment Bank routing is unavailable");
        this.paymentBankId = paymentBankId;
        this.provider = provider;
    }

    public Long getPaymentBankId() {
        return paymentBankId;
    }

    public PaymentProvider getProvider() {
        return provider;
    }
}
