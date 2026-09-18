package com.gnilc.fission.payment.strategy.collection;

import lombok.Value;

import java.math.BigDecimal;

/** 根据本地代收交易快照构造的回调绑定事实。 */
@Value
public class CollectionCallbackContext {
    /** 路由解析到的本地支付交易记录 ID。 */
    Long paymentTransactionId;
    /** 该交易保存的商户身份及回调验签配置。 */
    CollectionCallbackConfig config;
    /** 路由绑定的平台支付交易号。 */
    String transactionNo;
    /** 父交易的发起金额快照，单位 NGN，用于协议绑定校验；不是本次回调报送的原始付款金额。 */
    BigDecimal amount;
    /** 已绑定的 Provider 父交易编号；尚未取得时可为 {@code null}，已有值必须与回调相符。 */
    String providerTransactionNo;
}
