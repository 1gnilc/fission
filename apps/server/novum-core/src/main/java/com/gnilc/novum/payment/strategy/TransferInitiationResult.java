package com.gnilc.novum.payment.strategy;

public record TransferInitiationResult(
        TransferInitiationStatus status,
        String providerTransactionNo,
        String errorMessage) {
}
