package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;
import lombok.ToString;

/** 客户首次绑定提现账户的输入，需要验证支付密码。 */
@Data
public class WithdrawalAccountDto {
    /** 必填的已启用支付银行 ID。 */
    private Long paymentBankId;
    /** 必填户名，最多一百个 Unicode 码点，单个 ASCII 空格分隔文字且无首尾空白。 */
    private String accountHolder;

    /** 必填账号，最多六十四个可见 ASCII 字符，不允许小写字母和空白，校验后保留原值。 */
    @ToString.Exclude
    private String accountNumber;

    /** 客户当前六位支付密码，用于本次资金操作验证；不持久化、不输出日志。 */
    @ToString.Exclude
    private String paymentPassword;
}
