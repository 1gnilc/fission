package com.gnilc.fission.payment.strategy.collection;

/** Provider 代收查询的归一化状态，不直接作为充值状态。 */
public enum CollectionOrderStatus {
    /** Provider 尚未报告付款成功。 */
    UNPAID,
    /** Provider 查询报告付款成功。 */
    SUCCEEDED,
    /** Provider 查询报告失败或退款等未成功结果。 */
    FAILED
}
