package com.gnilc.fission.setting.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.Set;

/** 当前提现额度、费率及申请时间限制配置。 */
@Data
public class WithdrawalSettingVo {
    /** 提现手续费百分比，范围 0（含）至 100（不含），最多两位小数。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal feeRate;
    /** 允许申请提现的最小金额，单位为 NGN，必须为正整数。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal minAmount;
    /** 允许申请提现的最大金额，单位为 NGN，必须为不小于最小金额的正整数。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal maxAmount;
    /** 是否启用提现申请时间限制；关闭时不限制申请时间，但保留其他配置值。 */
    private boolean submissionWindowEnabled;
    /** 提现时间限制采用的星期集合；启用限制时不得为空。 */
    private Set<DayOfWeek> submissionWeekdays;
    /** 允许提现时段的本地开始时间，格式 HH:mm，包含该时刻。 */
    private String submissionStart;
    /** 允许提现时段的本地结束时间，格式 HH:mm，不包含该时刻；启用限制时必须晚于开始时间。 */
    private String submissionEnd;
    /** 提现时间限制采用的 IANA 时区，与工作日历时区独立。 */
    private String submissionTimeZone;
}
