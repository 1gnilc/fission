package com.gnilc.fission.withdrawal.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
public class TransferAttemptVo {
    private Long id;
    private String transactionNo;
    private PaymentTransactionStatus status;
    private Long paymentChannelId;
    private String channelTitle;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String appId;
    private String providerTransactionNo;
    @FormatBigDecimal
    private BigDecimal amount;
    private Instant initiatedAt;
    private String callbackUrl;
    private String errorMsg;
    private PaymentCompletionSource completionSource;
    private Long completionAdminId;
    private Instant completionTime;
    private String completionReason;
    private Instant createTime;
    private Instant updateTime;
}
