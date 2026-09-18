package com.gnilc.fission.payment.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderStatus;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 管理员辅助查询得到的 Provider 代收事实，不据此自动改变充值状态。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。
 */
@Value
public class CollectionOrderQueryVo {
    /** 经协议校验归一化的 Provider 代收订单状态。 */
    CollectionOrderStatus status;
    /** 通过订单绑定校验的 Provider 父交易编号。 */
    String providerTransactionNo;
    /** 查询展示的原始订单金额，单位 NGN；MCH-MD5 取 Provider 原始订单金额，SHPay 取本地发起金额快照，不是累计平台入账金额。 */
    @FormatBigDecimal
    BigDecimal originalAmount;
    /** Provider 查询报告的已付金额，单位 NGN，保留外部精度；查询本身不触发入账。 */
    @FormatBigDecimal
    BigDecimal paidAmount;
    /** 本次查询成功并形成结果的 UTC 时间点。 */
    Instant queriedAt;
}
