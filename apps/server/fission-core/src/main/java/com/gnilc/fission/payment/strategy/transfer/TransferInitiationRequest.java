package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;

/** 发起一次代付所需的交易、收款人和执行配置；构造时检查基本完整性，协议执行前还需验证整数金额。 */
@Value
public class TransferInitiationRequest {
    /** 本次执行使用的通道配置。 */
    TransferChannelConfig config;
    /** 本次执行不可变的平台支付交易号。 */
    String transactionNo;
    /** 本次代付净额，单位 NGN；构造时要求正数，发起协议进一步要求正整数。 */
    BigDecimal amount;
    /** 交易创建时冻结的 UTC 发起时间点，重试时复用。 */
    Instant initiatedAt;
    /** 用于接收 Provider 服务端通知的绝对回调地址。 */
    URI callbackUrl;
    /** 传给 Provider 的非空业务描述。 */
    String description;
    /** 必填的本次代付收款人及 Provider 银行路由代码。 */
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
        require(hasProviderExecutionIdentity(config),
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

    private static boolean hasProviderExecutionIdentity(
            TransferChannelConfig config) {
        boolean appId = !isBlank(config.getAppId());
        boolean channelCode = !isBlank(config.getProviderChannelCode());
        return appId != channelCode;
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
