package com.gnilc.fission.deposit.service;

import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import lombok.Value;

/** 同一次充值及其一对一代收支付交易的配对结果。 */
@Value
public class DepositRecords {
    /** 充值业务记录。 */
    DepositBo deposit;
    /** 引用该充值的代收支付交易，持有执行配置快照。 */
    PaymentTransactionBo transaction;
}
