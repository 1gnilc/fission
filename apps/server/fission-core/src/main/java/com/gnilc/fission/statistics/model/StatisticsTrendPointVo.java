package com.gnilc.fission.statistics.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 一个自然时间桶与查询范围交集内的运营指标，按当前真实客户分类计算。 每桶分别去重，客户可以出现在多个桶中，桶人数不可相加为区间总人数。 */
@Data
public class StatisticsTrendPointVo {
    /** 自然时间桶起点的 UTC 时间点，首桶可能早于查询下界；各指标仅覆盖桶与查询范围的交集。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant bucketStart;
    /** 范围内注册且当前归类真实、未删除的客户人数。 */
    private Long newCustomerCount;
    /** 范围内存在成功充值支付事实的当前真实客户去重人数；包含平台入账舍入为零的成功支付。 */
    private Long depositCustomerCount;
    /** 全历史首笔成功充值支付事实发生在范围内的当前真实客户人数。 */
    private Long firstDepositCustomerCount;
    /** 范围内成功充值支付事实的平台入账金额合计，单位为 NGN、两位小数，不含赠金和推荐奖励，按当前真实客户分类筛选。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal depositAmount;
    /** 范围内已支付提现的申请金额合计，单位为 NGN，包含手续费，按 paidTime 及当前真实客户分类筛选。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal withdrawalAmount;
    /** 至少一个 UTC 活跃小时与范围相交的当前真实客户去重人数，不等同于当前在线人数。 */
    private Long activeCustomerCount;
}
