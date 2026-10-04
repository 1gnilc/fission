package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;

/** 发起代付所需的不可变交易事实、收款人和通道 Snapshot。 */
@Value
public class TransferInitiationRequest {
    TransferChannelConfig config;
    String transactionNo;
    BigDecimal amount;
    Instant initiatedAt;
    URI callbackUrl;
    String description;
    TransferRecipient recipient;

    public TransferInitiationRequest(
            TransferChannelConfig config,
            String transactionNo,
            BigDecimal amount,
            Instant initiatedAt,
            URI callbackUrl,
            String description,
            TransferRecipient recipient) {
        require(config != null, "Transfer config is missing");
        require(isAbsolute(config.getEndpoint()),
                "Transfer Endpoint is invalid");
        require(isAbsolute(callbackUrl),
                "Transfer Callback URL is invalid");
        require(recipient != null, "Transfer Recipient is missing");
        require(amount != null && amount.signum() > 0,
                "Transfer Amount is invalid");
        require(initiatedAt != null, "Transfer Initiated At is missing");
        require(!isBlank(config.getMchId()),
                "Transfer Merchant ID is missing");
        require(!isBlank(config.getSecret()), "Transfer Secret is missing");
        require(!isBlank(transactionNo),
                "Payment Transaction Number is missing");
        require(!isBlank(description), "Transfer Description is missing");
        require(!isBlank(recipient.getProviderBankCode()),
                "Provider Bank Code is missing");
        require(!isBlank(recipient.getAccountHolder()),
                "Account Holder is missing");
        require(!isBlank(recipient.getAccountNumber()),
                "Account Number is missing");
        require(hasCompatibleProviderExecutionIdentity(config),
                "Transfer Provider execution identity is invalid");
        this.config = config;
        this.transactionNo = transactionNo;
        this.amount = amount;
        this.initiatedAt = initiatedAt;
        this.callbackUrl = callbackUrl;
        this.description = description;
        this.recipient = recipient;
    }

    private static boolean isAbsolute(URI value) {
        return value != null && value.isAbsolute() && value.getHost() != null;
    }

    private static boolean hasCompatibleProviderExecutionIdentity(
            TransferChannelConfig config) {
        boolean appId = !isBlank(config.getAppId());
        boolean channelCode = !isBlank(config.getProviderChannelCode());
        return !appId || !channelCode;
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new IllegalArgumentException(message);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
