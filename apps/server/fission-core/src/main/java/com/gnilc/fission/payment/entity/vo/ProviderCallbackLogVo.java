package com.gnilc.fission.payment.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
public class ProviderCallbackLogVo {
    private Long id;
    private Long paymentSubTransactionId;
    private PaymentSubTransactionType paymentType;
    private PaymentSubTransactionOutcome outcome;
    private String paymentNo;
    @FormatBigDecimal
    private BigDecimal amount;
    @FormatBigDecimal
    private BigDecimal providerAmount;
    private Instant createTime;
    private String transactionNo;
    private String contentType;
    private ProviderCallbackLogResult result;
    private String message;
    private Integer httpStatus;
    private Boolean truncated;
}
