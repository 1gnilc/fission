package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;

/** 管理员人工确认指定代付尝试成功或失败的输入。 */
@Data
public class TransferReconciliationDto {
    /** 必填；管理员本次操作所依据的 Transfer Attempt 交易号，必须属于目标提现，不得替换为最新交易号。 */
    private String expectedTransactionNo;
    /** 可选原因，最多五百个 Unicode 码点；{@code null} 或仅空白按未提供处理，非空内容不允许首尾空白。 */
    private String reason;
}
