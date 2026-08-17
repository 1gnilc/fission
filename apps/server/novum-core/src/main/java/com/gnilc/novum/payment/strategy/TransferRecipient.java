package com.gnilc.novum.payment.strategy;

public record TransferRecipient(
        String bankCode,
        String accountHolder,
        String accountNumber) {
    @Override
    public String toString() {
        return "TransferRecipient[bankCode=" + bankCode
                + ", accountHolder=" + accountHolder
                + ", accountNumber=[REDACTED]]";
    }
}
