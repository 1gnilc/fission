package com.gnilc.novum.withdrawal.entity.dto;

import lombok.Data;
import lombok.ToString;

/** Customer Withdrawal Account mutation 输入。 */
@Data
public class WithdrawalAccountDto {
    private String holder;
    private String accountNumber;
    private String bankCode;

    @ToString.Exclude
    private String paymentPassword;
}
