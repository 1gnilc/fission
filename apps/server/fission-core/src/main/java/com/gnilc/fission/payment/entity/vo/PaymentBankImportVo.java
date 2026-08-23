package com.gnilc.fission.payment.entity.vo;

import lombok.Value;

@Value
public class PaymentBankImportVo {
    int createdCount;
    int mergedCount;
    int unchangedCount;
}
