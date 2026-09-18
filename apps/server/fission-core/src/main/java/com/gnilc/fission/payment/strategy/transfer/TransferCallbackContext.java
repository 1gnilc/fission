package com.gnilc.fission.payment.strategy.transfer;

import lombok.Value;

import java.math.BigDecimal;

/** 根据本地代付尝试快照构造的回调绑定事实。 */
@Value
public class TransferCallbackContext {
    /** 路由解析到的本地支付交易记录 ID。 */
    Long paymentTransactionId;
    /** 该交易保存的商户身份及回调验签配置。 */
    TransferCallbackConfig config;
    /** 路由绑定的平台支付交易号。 */
    String transactionNo;
    /** 本次代付尝试的正整数 NGN 净额快照，用于回调金额绑定校验。 */
    BigDecimal amount;
    /** 已绑定的 Provider 父交易编号；尚未取得时可为 {@code null}，已有值必须与回调相符。 */
    String providerTransactionNo;
}
