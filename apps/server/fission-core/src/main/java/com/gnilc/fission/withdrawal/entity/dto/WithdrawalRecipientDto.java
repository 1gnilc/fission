package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;

@Data
public class WithdrawalRecipientDto {
    private Long paymentBankId;
    private String accountHolder;
    private String accountNumber;
    private String reason;
}
