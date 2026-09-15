package com.gnilc.fission.setting.entity.dto;

import lombok.Data;

import java.time.DayOfWeek;
import java.util.Set;

/** Withdrawal Setting 组写入输入。 */
@Data
public class WithdrawalSettingDto {
    private String dailyLimit;
    private String feeRate;
    private String minAmount;
    private String maxAmount;
    private Boolean submissionWindowEnabled;
    private Set<DayOfWeek> submissionWeekdays;
    private String submissionStart;
    private String submissionEnd;
    private String submissionTimeZone;
}
