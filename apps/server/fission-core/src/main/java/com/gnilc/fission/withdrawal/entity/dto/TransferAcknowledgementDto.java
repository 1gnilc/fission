package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;

/** 管理员确认指定代付尝试已受理的输入，不代表资金已到账。 */
@Data
public class TransferAcknowledgementDto {
    /** 必填；管理员本次操作所依据的 Transfer Attempt 交易号，必须属于目标提现，不得替换为最新交易号。 */
    private String expectedTransactionNo;
}
