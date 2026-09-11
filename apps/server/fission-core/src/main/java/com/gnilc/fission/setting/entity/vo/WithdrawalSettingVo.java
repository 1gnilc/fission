package com.gnilc.fission.setting.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.Set;

/** Withdrawal Setting 组输出。 */
@Data
public class WithdrawalSettingVo {
    @FormatBigDecimal
    private BigDecimal feeRate;
    @FormatBigDecimal
    private BigDecimal minAmount;
    @FormatBigDecimal
    private BigDecimal maxAmount;
    private boolean submissionWindowEnabled;
    private Set<DayOfWeek> submissionWeekdays;
    private String submissionStart;
    private String submissionEnd;
    private String submissionTimeZone;
}
