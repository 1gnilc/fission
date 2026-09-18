package com.gnilc.fission.payment.strategy.transfer;

/** Provider 代付查询的归一化状态，供人工核查使用。 */
public enum TransferOrderStatus {
    /** Provider 已接收代付请求。 */
    ACCEPTED,
    /** Provider 仍在处理代付。 */
    PROCESSING,
    /** Provider 查询报告代付成功。 */
    SUCCEEDED,
    /** Provider 查询报告代付失败。 */
    FAILED,
    /** Provider 查询报告代付被拒绝。 */
    REJECTED
}
