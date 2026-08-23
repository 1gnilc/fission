package com.gnilc.fission.payment.entity.dto;

import lombok.Data;

import java.util.List;

@Data
public class PaymentBankImportDto {
    private List<Long> channelTags;
    private List<PaymentBankImportRowDto> banks;
}
