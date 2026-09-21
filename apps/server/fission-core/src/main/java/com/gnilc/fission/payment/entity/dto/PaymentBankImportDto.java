package com.gnilc.fission.payment.entity.dto;

import com.gnilc.fission.payment.entity.enums.PaymentBankImportMode;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

import java.util.List;

@Data
public class PaymentBankImportDto {
    private PaymentProvider provider;
    private PaymentBankImportMode mode = PaymentBankImportMode.NORMAL;
    private List<PaymentBankImportRowDto> banks;
}
