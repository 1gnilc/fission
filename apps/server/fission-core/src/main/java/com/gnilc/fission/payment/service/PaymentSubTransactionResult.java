package com.gnilc.fission.payment.service;

import lombok.Value;

/** 一次支付结果应用的分类及权威子交易身份。 */
@Value
public class PaymentSubTransactionResult {
    /** 新应用、重复投递或事实冲突的处理分类。 */
    PaymentSubTransactionStatus status;
    /** 已创建或已匹配的权威子交易 ID；没有对应记录的冲突可为 {@code null}。 */
    Long subTransactionId;
}
