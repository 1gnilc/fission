package com.gnilc.fission.payment.entity.vo;

import lombok.Data;

import java.util.List;

@Data
public class PaymentBankVo {
    private Long id;
    private String name;
    private String symbol;
    private List<PaymentProviderBankCodeVo> providerBankCodes;
    private Boolean enabled;
}
