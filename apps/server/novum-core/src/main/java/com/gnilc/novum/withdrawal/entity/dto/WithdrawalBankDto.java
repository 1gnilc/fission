package com.gnilc.novum.withdrawal.entity.dto;

import lombok.Data;

/** Withdrawal Bank 创建和完整更新输入。 */
@Data
public class WithdrawalBankDto {
    private String name;
    private String code;
    private Boolean status;
}
