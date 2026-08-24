package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;
import lombok.ToString;

@Data
public class WithdrawalSubmitDto {
    private String amount;
    @ToString.Exclude
    private String paymentPassword;
}
