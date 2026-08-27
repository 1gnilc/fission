package com.gnilc.fission.payment.entity.dto;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

@Data
public class PaymentProviderBankCodeDto {
    private PaymentProvider provider;
    private String bankCode;
}
