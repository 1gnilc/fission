package com.gnilc.novum.payment.entity.dto;

import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import lombok.Data;

@Data
public class PaymentBankDto {
    private PaymentProvider provider;
    private String providerChannelCode;
    private String name;
    private String bankCode;
    private Boolean enabled;
}
