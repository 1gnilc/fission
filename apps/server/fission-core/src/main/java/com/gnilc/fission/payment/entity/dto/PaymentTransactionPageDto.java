package com.gnilc.fission.payment.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.Instant;

@Data
@EqualsAndHashCode(callSuper = true)
public class PaymentTransactionPageDto extends PageParams {
    private String transactionNo;
    private String providerTransactionNo;
    private PaymentTransactionType type;
    private PaymentTransactionStatus status;
    private PaymentProvider provider;
    private Instant initiatedFrom;
    private Instant initiatedTo;
}
