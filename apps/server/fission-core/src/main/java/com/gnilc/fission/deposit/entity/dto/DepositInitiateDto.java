package com.gnilc.fission.deposit.entity.dto;

import lombok.Data;

/** Customer Deposit 发起输入。 */
@Data
public class DepositInitiateDto {
    private String amount;
    private Long paymentChannelId;
    private String redirectUrl;
}
