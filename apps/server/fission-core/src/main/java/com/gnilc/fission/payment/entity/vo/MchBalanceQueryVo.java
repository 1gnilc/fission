package com.gnilc.fission.payment.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 商户余额辅助查询结果；成功查询后同步刷新通道最近可用余额。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。
 */
@Value
public class MchBalanceQueryVo {
    /** Provider 报告的商户总余额，单位 NGN，保留最多六位有效小数；未提供时为 {@code null}。 */
    @FormatBigDecimal
    BigDecimal totalAmount;
    /** Provider 报告的商户冻结余额，单位 NGN，保留最多六位有效小数；未提供时为 {@code null}。 */
    @FormatBigDecimal
    BigDecimal frozenAmount;
    /** Provider 报告的商户可用余额，单位 NGN，非负且最多六位有效小数，成功结果中非空。 */
    @FormatBigDecimal
    BigDecimal availableAmount;
    /** 本次查询成功并形成结果的 UTC 时间点。 */
    Instant queriedAt;
}
