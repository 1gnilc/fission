package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

/** 代付收款人 Snapshot；Provider Bank Code 在 Transfer Attempt 创建时冻结。 */
@Value
public class TransferRecipient {
    String providerBankCode;
    String accountHolder;
    String accountNumber;

    @Override
    public String toString() {
        return "TransferRecipient[providerBankCode=" + providerBankCode
                + ", accountHolder=" + accountHolder
                + ", accountNumber=[REDACTED]]";
    }
}
