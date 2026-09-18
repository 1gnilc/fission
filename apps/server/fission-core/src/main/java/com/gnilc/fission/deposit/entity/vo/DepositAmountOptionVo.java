package com.gnilc.fission.deposit.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 管理员查看的充值金额选项。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。 */
@Data
public class DepositAmountOptionVo {
    /** 充值金额选项 ID。 */
    private Long id;
    /** 记录创建的 UTC 时间点。 */
    private Instant createTime;
    /** 记录最近更新的 UTC 时间点；尚未更新时可为 {@code null}。 */
    private Instant updateTime;
    /** 可选充值本金，单位 NGN，正数且最多两位有效小数。 */
    @FormatBigDecimal
    private BigDecimal amount;
    /** 该金额选项对应的赠金，单位 NGN，非负且最多两位有效小数。 */
    @FormatBigDecimal
    private BigDecimal gift;
}
