package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;
import lombok.ToString;

/** 管理员保存指定客户提现账户的输入，可创建或替换已保存账户。 */
@Data
public class CustomerWithdrawalAccountDto {
    /** 必填的目标客户 ID。 */
    private Long customerId;
    /** 必填的已启用支付银行 ID。 */
    private Long paymentBankId;
    /** 必填户名，最多一百个 Unicode 码点，单个 ASCII 空格分隔文字且无首尾空白。 */
    private String accountHolder;

    /** 必填账号，最多六十四个可见 ASCII 字符，不允许小写字母和空白，校验后保留原值。 */
    @ToString.Exclude
    private String accountNumber;
}
