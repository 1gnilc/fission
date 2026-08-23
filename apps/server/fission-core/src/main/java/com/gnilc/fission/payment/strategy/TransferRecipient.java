package com.gnilc.fission.payment.strategy;

import lombok.Value;

/** 代付收款人 Snapshot；Bank Code 来自提现收款账户。 */
@Value
public class TransferRecipient {
    String bankCode;
    String accountHolder;
    String accountNumber;

    @Override
    public String toString() {
        return "TransferRecipient[bankCode=" + bankCode
                + ", accountHolder=" + accountHolder
                + ", accountNumber=[REDACTED]]";
    }
}
