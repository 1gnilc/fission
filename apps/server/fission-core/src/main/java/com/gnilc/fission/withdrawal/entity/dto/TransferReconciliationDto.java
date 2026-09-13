package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;

@Data
public class TransferReconciliationDto {
    private String expectedTransactionNo;
    private String reason;
}
