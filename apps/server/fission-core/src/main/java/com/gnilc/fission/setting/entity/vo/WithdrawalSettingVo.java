package com.gnilc.fission.setting.entity.vo;

import lombok.Data;

import java.time.DayOfWeek;
import java.util.Set;

/** Withdrawal Setting 组输出。 */
@Data
public class WithdrawalSettingVo {
    private String feeRate;
    private String minAmount;
    private String maxAmount;
    private boolean submissionWindowEnabled;
    private Set<DayOfWeek> submissionWeekdays;
    private String submissionStart;
    private String submissionEnd;
    private String submissionTimeZone;
}
