package com.gnilc.fission.payment.service;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;

import java.util.Map;

/** Provider-specific routing codes owned by one Payment Bank. */
public final class PaymentBankRouting {
    private final Long paymentBankId;
    private final String bankName;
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
