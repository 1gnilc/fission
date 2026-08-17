package com.gnilc.novum.withdrawal.entity.vo;

import com.gnilc.novum.payment.strategy.TransferInitiationStatus;
import lombok.Data;

@Data
public class TransferInitiationVo {
    private String transactionNo;
    private TransferInitiationStatus status;
    private String errorMessage;
}
