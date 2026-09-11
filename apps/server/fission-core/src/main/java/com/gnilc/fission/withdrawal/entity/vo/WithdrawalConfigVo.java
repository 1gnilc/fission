package com.gnilc.fission.withdrawal.entity.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.common.jackson.FormatBigDecimalSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Set;

/** Mobile Withdrawal 一致配置响应。 */
@Data
public class WithdrawalConfigVo {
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
    private boolean submissionAllowed;
    @JsonSerialize(contentUsing = FormatBigDecimalSerializer.class)
    private List<BigDecimal> amounts;
}
