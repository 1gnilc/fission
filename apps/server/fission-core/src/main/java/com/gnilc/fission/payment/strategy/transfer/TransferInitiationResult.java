package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

/** 代付发起成功结果；非成功结果必须抛出语义异常。 */
@Value
public class TransferInitiationResult {
    String providerTransactionNo;
}
