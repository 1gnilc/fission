package com.gnilc.fission.payment.strategy.transfer;

/** Provider 代付订单查询返回的归一化状态。 */
public enum TransferOrderStatus {
    ACCEPTED,
    PROCESSING,
    SUCCEEDED,
    FAILED,
    REJECTED
}
