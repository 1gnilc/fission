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
        if (config == null
                || !isAbsolute(config.getEndpoint())
                || !isAbsolute(callbackUrl)
                || recipient == null
                || amount == null
                || amount.signum() <= 0
                || initiatedAt == null
                || !hasProviderExecutionIdentity(config)
                || isAnyBlank(
                config.getMchId(),
                config.getSecret(),
                transactionNo,
                description,
                recipient.getProviderBankCode(),
                recipient.getAccountHolder(),
                recipient.getAccountNumber())) {
            throw new IllegalArgumentException("Transfer request is invalid");
        }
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

    private static boolean isAnyBlank(String... values) {
        for (String value : values) {
            if (value == null || value.isBlank()) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasProviderExecutionIdentity(
            TransferChannelConfig config) {
        boolean appId = config != null && !isBlank(config.getAppId());
        boolean channelCode = config != null
                && !isBlank(config.getProviderChannelCode());
        return appId != channelCode;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
