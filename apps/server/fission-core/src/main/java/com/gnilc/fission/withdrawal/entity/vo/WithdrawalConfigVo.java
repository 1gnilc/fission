package com.gnilc.fission.withdrawal.entity.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.common.jackson.FormatBigDecimalSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Set;

/**
 * 客户提交提现时展示的手续费、金额范围与时间窗口配置。 金额、费率及金额列表元素以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。
 */
@Data
public class WithdrawalConfigVo {
    /** 当前手续费百分比，数值一表示百分之一。 */
    @FormatBigDecimal
    private BigDecimal feeRate;
    /** 允许的申请金额下限，单位 NGN，整数且包含边界。 */
    @FormatBigDecimal
    private BigDecimal minAmount;
    /** 允许的申请金额上限，单位 NGN，整数且包含边界。 */
    @FormatBigDecimal
    private BigDecimal maxAmount;
    /** 是否启用提现提交时间窗口；关闭后不受星期及时段限制。 */
    private boolean submissionWindowEnabled;
    /** 允许提交的星期集合，按提现窗口配置时区解释。 */
    private Set<DayOfWeek> submissionWeekdays;
    /** 窗口配置时区中的开始时刻字符串，包含边界。 */
    private String submissionStart;
    /** 窗口配置时区中的结束时刻字符串，不包含边界。 */
    private String submissionEnd;
    /** 生成响应时的当前时间是否落在允许提交窗口内；不代表其他提现校验已通过。 */
    private boolean submissionAllowed;
    /** 当前配置范围内的预定义整数 NGN 金额，按金额升序返回。 */
    @JsonSerialize(contentUsing = FormatBigDecimalSerializer.class)
    private List<BigDecimal> amounts;
}
