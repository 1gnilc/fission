package com.gnilc.fission.payment.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
public class PaymentTransactionVo {
    private Long id;
    private String transactionNo;
    private PaymentTransactionType type;
    private Long refId;
    private PaymentOperation operation;
    @FormatBigDecimal
    private BigDecimal amount;
    private PaymentTransactionStatus status;
    private String channelTitle;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String appId;
    private String providerTransactionNo;
    private Instant initiatedAt;
    private Instant createTime;
    private Instant completionTime;
}
