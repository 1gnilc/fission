package com.gnilc.fission.payment.service;

/** 支付子交易应用结果，不等同于付款成功或失败。 */
public enum PaymentSubTransactionStatus {
    /** 首次接受该支付事实，已应用应有业务影响。 */
    APPLIED,
    /** 与已有权威事实一致的重复结果，不重复应用业务影响。 */
    DUPLICATE,
    /** 输入事实与既有状态或权威结果冲突，没有覆盖已有结论。 */
    CONFLICT
}
