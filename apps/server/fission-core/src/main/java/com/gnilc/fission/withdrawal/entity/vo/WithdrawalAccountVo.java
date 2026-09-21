package com.gnilc.fission.withdrawal.entity.vo;

import lombok.Data;

/** Customer 可见的 Withdrawal Account。 */
@Data
public class WithdrawalAccountVo {
    private Long id;
    private Long paymentBankId;
    private String accountHolder;
    private String dialCode;
    private String phone;
    private String accountNumber;
    private String bankName;
    private Boolean available;
    private String unavailableReason;
}
