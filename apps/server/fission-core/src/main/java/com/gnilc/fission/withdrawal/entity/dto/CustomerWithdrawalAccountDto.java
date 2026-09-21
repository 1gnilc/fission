package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;
import lombok.ToString;

/** Admin 保存指定 Customer Withdrawal Account 的输入。 */
@Data
public class CustomerWithdrawalAccountDto {
    private Long customerId;
    private Long paymentBankId;
    private String accountHolder;
    private String dialCode;
    @ToString.Exclude
    private String phone;

    @ToString.Exclude
    private String accountNumber;
}
