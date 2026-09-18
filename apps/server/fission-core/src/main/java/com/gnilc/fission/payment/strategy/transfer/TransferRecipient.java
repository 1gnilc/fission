package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

/** 本次代付执行所需的收款人快照，Provider 银行代码在尝试创建时冻结。 */
@Value
public class TransferRecipient {
    /** 尝试创建时按所选 Provider 冻结的银行路由代码，必填。 */
    String providerBankCode;
    /** 本次提现保存的收款户名，必填。 */
    String accountHolder;
    /** 本次提现保存的完整收款账号，必填且字符串表示中隐藏。 */
    String accountNumber;

    @Override
    public String toString() {
        return "TransferRecipient[providerBankCode=" + providerBankCode
                + ", accountHolder=" + accountHolder
                + ", accountNumber=[REDACTED]]";
    }
}
