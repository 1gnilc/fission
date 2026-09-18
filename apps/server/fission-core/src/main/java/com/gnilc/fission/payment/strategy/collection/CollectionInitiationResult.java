package com.gnilc.fission.payment.strategy.collection;

import lombok.Value;

import java.net.URI;

/** 可信代收发起成功结果；失败通过语义异常返回。 */
@Value
public class CollectionInitiationResult {
    /** 经校验可用于客户付款的收银台 HTTPS 地址。 */
    URI checkoutUrl;
    /** 本次 Provider 父交易编号，正常成功结果必须提供。 */
    String providerTransactionNo;
}
