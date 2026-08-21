package com.gnilc.novum.withdrawal.entity.dto;

import lombok.Data;

@Data
public class WithdrawalRecipientDto {
    private String bankCode;
    private String bankName;
    private String accountHolder;
    private String accountNumber;
    private String reason;
}
