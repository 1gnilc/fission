package com.gnilc.novum.withdrawal.entity.dto;

import lombok.Data;
import lombok.ToString;

/** Customer Withdrawal 提交输入。 */
@Data
public class WithdrawalSubmitDto {
    private Long accountId;
    private String amount;
    @ToString.Exclude
    private String paymentPassword;
}
