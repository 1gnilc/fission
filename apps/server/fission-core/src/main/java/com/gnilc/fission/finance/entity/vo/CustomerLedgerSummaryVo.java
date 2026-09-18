package com.gnilc.fission.finance.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 当前客户可见的余额流水摘要。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。 */
@Data
public class CustomerLedgerSummaryVo {
    /** 余额变动的业务类型。 */
    private LedgerType type;
    /** 余额增加或减少的方向，必须与业务类型的规范方向一致。 */
    private LedgerDirection direction;
    /** 本次余额变化的正数金额，单位 NGN、两位小数；加减方向由业务类型确定。 */
    @FormatBigDecimal
    private BigDecimal amount;
    /** 本次变动前的可用余额快照，单位 NGN、两位小数。 */
    @FormatBigDecimal
    private BigDecimal balanceBefore;
    /** 本次变动后的可用余额快照，单位 NGN、两位小数，与余额更新原子提交。 */
    @FormatBigDecimal
    private BigDecimal balanceAfter;
    /** 余额变动证据创建的 UTC 时间点。 */
    private Instant createTime;
}
