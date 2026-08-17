package com.gnilc.novum.payment.entity.vo;

import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import lombok.Data;

@Data
public class PaymentBankVo {
    private Long id;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String name;
    private String bankCode;
    private Boolean enabled;
}
