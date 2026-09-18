package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;
import lombok.ToString;

/** 客户提交提现的金额和支付密码；服务端另外校验资格、账户及提交窗口。 */
@Data
public class WithdrawalSubmitDto {
    /** 必填的正整数 NGN 金额字符串，必须匹配当前金额选项且位于配置上下限，最多十七位整数。 */
    private String amount;
    /** 客户当前六位支付密码，用于本次资金操作验证；不持久化、不输出日志。 */
    @ToString.Exclude
    private String paymentPassword;
}
