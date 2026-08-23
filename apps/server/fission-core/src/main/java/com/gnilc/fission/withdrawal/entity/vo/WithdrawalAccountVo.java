package com.gnilc.fission.withdrawal.entity.vo;

import lombok.Data;

/** Customer 可见的 Withdrawal Account。 */
@Data
public class WithdrawalAccountVo {
    private Long id;
    private Long paymentBankId;
    private String accountHolder;
    private String accountNumber;
    private String bankCode;
    private String bankName;
    private Boolean available;
}
