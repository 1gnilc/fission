package com.gnilc.fission.payment.service;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;

import java.util.Map;

/** 一个支付银行当前可用的 Provider 路由值集合；构造时复制映射供选择通道使用。 */
public final class PaymentBankRouting {
    /** 路由集合所属支付银行 ID。 */
    private final Long paymentBankId;
    /** 构建路由集合时的银行展示名称。 */
    private final String bankName;
    /** Provider 到银行代码的不可修改映射；缺少键表示不支持对应 Provider。 */
    private final Map<PaymentProvider, String> providerBankCodes;

    public PaymentBankRouting(
            Long paymentBankId,
            String bankName,
            Map<PaymentProvider, String> providerBankCodes) {
        this.paymentBankId = paymentBankId;
        this.bankName = bankName;
        this.providerBankCodes = Map.copyOf(providerBankCodes);
    }

    public Long getPaymentBankId() {
        return paymentBankId;
    }

    public String getBankName() {
        return bankName;
    }

    public Map<PaymentProvider, String> getProviderBankCodes() {
        return providerBankCodes;
    }

    public boolean supports(PaymentProvider provider) {
        return providerBankCodes.containsKey(provider);
    }

    public String requireProviderBankCode(PaymentProvider provider) {
        String bankCode = providerBankCodes.get(provider);
        if (bankCode == null) {
            throw new PaymentBankRoutingException(paymentBankId, provider);
        }
        return bankCode;
    }
}
