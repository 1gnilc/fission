package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;
import lombok.ToString;

/** Customer Withdrawal Account mutation 输入。 */
@Data
public class WithdrawalAccountDto {
    private Long paymentBankId;
    private String accountHolder;
    private String dialCode;
    @ToString.Exclude
    private String phone;

    @ToString.Exclude
    private String accountNumber;

    @ToString.Exclude
    private String paymentPassword;
}
