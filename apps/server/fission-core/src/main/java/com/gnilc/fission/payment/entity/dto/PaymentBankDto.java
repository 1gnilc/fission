package com.gnilc.fission.payment.entity.dto;

import lombok.Data;

import java.util.List;

@Data
public class PaymentBankDto {
    private String name;
    private List<PaymentProviderBankCodeDto> providerBankCodes;
    private Boolean enabled;
}
