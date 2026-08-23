package com.gnilc.fission.customer.entity.enums;

/** Customer 支付密码验证结果。 */
public enum PasswordVerifyResult {
    /** 支付密码正确。 */
    CORRECT,
    /** 支付密码错误或未设置。 */
    INCORRECT,
    /** Customer 支付密码已锁定，无需执行 BCrypt 匹配即拒绝验证。 */
    LOCKED
}
