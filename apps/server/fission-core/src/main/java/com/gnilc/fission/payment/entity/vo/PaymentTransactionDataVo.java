package com.gnilc.fission.payment.entity.vo;

import lombok.Value;

/** 管理员查看的最近一次发起请求和响应原文。 */
@Value
public class PaymentTransactionDataVo {
    /** 最近一次发起请求的完整原文，外呼前独立事务保存；可能含敏感值，不参与对象字符串。 */
    String requestData;
    /** 最近一次发起响应的完整原文，解析和验签前独立事务保存；重试记录新请求时先清空旧响应。 */
    String responseData;
}
