package com.gnilc.fission.customer.entity.enums;

/** 客户支付密码的校验结果。 */
public enum PasswordVerifyResult {
    /** 支付密码正确。 */
    CORRECT,
    /** 支付密码错误或尚未设置。 */
    INCORRECT,
    /** 支付密码已锁定，无需执行 BCrypt 匹配即拒绝本次验证。 */
    LOCKED
}
