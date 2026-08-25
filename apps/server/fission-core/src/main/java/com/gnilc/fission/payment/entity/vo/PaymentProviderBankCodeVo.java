package com.gnilc.fission.payment.entity.vo;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

@Data
public class PaymentProviderBankCodeVo {
    private PaymentProvider provider;
    private String bankCode;
}
