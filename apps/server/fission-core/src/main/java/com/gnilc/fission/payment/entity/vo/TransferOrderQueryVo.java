package com.gnilc.fission.payment.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderStatus;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 管理员辅助查询得到的 Provider 代付事实，不自动推进提现状态。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。
 */
@Value
public class TransferOrderQueryVo {
    /** 经协议校验归一化的 Provider 代付订单状态。 */
    TransferOrderStatus status;
    /** 通过订单绑定校验的 Provider 父交易编号。 */
    String providerTransactionNo;
    /** Provider 报告并与交易绑定校验的代付金额，单位 NGN，正整数。 */
    @FormatBigDecimal
    BigDecimal transferAmount;
    /** 本次查询成功并形成结果的 UTC 时间点。 */
    Instant queriedAt;
}
