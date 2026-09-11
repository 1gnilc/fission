package com.gnilc.fission.deposit.entity.dto;

import lombok.Data;

/** 手工完成 Deposit 的输入。 */
@Data
public class DepositCompletionDto {
    private String providerAmount;
    private String reason;
}
