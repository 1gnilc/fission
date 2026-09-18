package com.gnilc.fission.withdrawal.entity.vo;

import lombok.Data;

/** 客户已保存提现账户及其银行当前可用性。 */
@Data
public class WithdrawalAccountVo {
    /** 提现账户记录 ID。 */
    private Long id;
    /** 关联的支付银行 ID。 */
    private Long paymentBankId;
    /** 收款账户户名，校验通过后按原值保存。 */
    private String accountHolder;
    /** 完整收款账号；与支付银行 ID 共同构成唯一账户身份。 */
    private String accountNumber;
    /** 关联银行当前名称；银行不存在时可为 {@code null}。 */
    private String bankName;
    /** 关联银行存在且当前启用时为真；不表示客户已满足所有提现资格。 */
    private Boolean available;
}
