package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;

@Data
public class TransferRetryDto {
    private String expectedTransactionNo;
}
