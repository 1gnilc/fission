package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;

/** 管理员审计变更某笔提现收款人的输入，不修改客户已保存的提现账户。 */
@Data
public class WithdrawalRecipientDto {
    /** 必填的已启用支付银行 ID。 */
    private Long paymentBankId;
    /** 必填户名，最多一百个 Unicode 码点，单个 ASCII 空格分隔文字且无首尾空白。 */
    private String accountHolder;
    /** 必填的完整收款账号，最多一百九十一个 Unicode 码点且无首尾空白；本输入不采用保存账户的六十四字符 ASCII 限制。 */
    private String accountNumber;
    /** 可选原因，最多五百个 Unicode 码点；{@code null} 或仅空白按未提供处理，非空内容不允许首尾空白。 */
    private String reason;
}
