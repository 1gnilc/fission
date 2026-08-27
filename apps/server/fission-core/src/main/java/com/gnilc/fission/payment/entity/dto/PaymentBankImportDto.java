package com.gnilc.fission.payment.entity.dto;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

import java.util.List;

@Data
public class PaymentBankImportDto {
    private PaymentProvider provider;
    private List<PaymentBankImportRowDto> banks;
}
