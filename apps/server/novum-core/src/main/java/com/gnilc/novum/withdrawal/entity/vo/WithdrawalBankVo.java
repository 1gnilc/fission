package com.gnilc.novum.withdrawal.entity.vo;

import lombok.Data;

/** Withdrawal Bank 输出。 */
@Data
public class WithdrawalBankVo {
    private Long id;
    private String name;
    private String code;
    private Boolean status;
}
