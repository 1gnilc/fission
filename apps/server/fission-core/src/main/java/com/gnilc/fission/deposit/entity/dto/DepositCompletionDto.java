package com.gnilc.fission.deposit.entity.dto;

import lombok.Data;

/** Admin 手工完成 Deposit 的唯一客户端输入。 */
@Data
public class DepositCompletionDto {
    private String amount;
    private String reason;
}
