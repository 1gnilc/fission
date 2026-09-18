package com.gnilc.fission.payment.strategy.collection;

import lombok.Value;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;

/** 发起代收所需的交易事实和通道快照；协议实现负责验证输入。 */
@Value
public class CollectionInitiationRequest {
    /** 本次执行使用的通道配置。 */
    CollectionChannelConfig config;
    /** 本次执行不可变的平台支付交易号。 */
    String transactionNo;
    /** 发起代收的目标本金快照，单位 NGN，正数且最多两位有效小数。 */
    BigDecimal amount;
    /** 交易创建时冻结的 UTC 发起时间点，重试时复用。 */
    Instant initiatedAt;
    /** 用于接收 Provider 服务端通知的绝对回调地址。 */
    URI callbackUrl;
    /** 客户浏览器在收银台付款后返回的地址，与后端回调地址不同。 */
    URI redirectUrl;
    /** 传给 Provider 的非空业务描述。 */
    String description;
}
