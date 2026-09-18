package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;

/** 重试同一个尚未确定发起结果的代付尝试，不创建新的尝试。 */
@Data
public class TransferRetryDto {
    /** 必填；管理员本次操作所依据的 Transfer Attempt 交易号，必须属于目标提现，不得替换为最新交易号。 */
    private String expectedTransactionNo;
}
