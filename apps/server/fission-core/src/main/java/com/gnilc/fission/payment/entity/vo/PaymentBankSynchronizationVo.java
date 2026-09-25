package com.gnilc.fission.payment.entity.vo;

import lombok.Data;

@Data
public class PaymentBankSynchronizationVo {
    private int succeededCount;
    private int failedCount;
}
