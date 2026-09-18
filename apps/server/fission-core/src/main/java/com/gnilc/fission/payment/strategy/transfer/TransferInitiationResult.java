package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

/** Provider 已可信受理代付发起的结果，尚不表示最终支付成功。 */
@Value
public class TransferInitiationResult {
    /** Provider 返回的非空父交易编号，用于绑定本次代付尝试。 */
    String providerTransactionNo;
}
