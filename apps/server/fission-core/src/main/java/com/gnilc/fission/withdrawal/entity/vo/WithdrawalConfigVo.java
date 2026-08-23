package com.gnilc.fission.withdrawal.entity.vo;

import lombok.Data;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Set;

/** Mobile Withdrawal 一致配置响应。 */
@Data
public class WithdrawalConfigVo {
    private String feeRate;
    private String minAmount;
    private String maxAmount;
    private boolean submissionWindowEnabled;
    private Set<DayOfWeek> submissionWeekdays;
    private String submissionStart;
    private String submissionEnd;
    private boolean submissionAllowed;
    private List<String> amounts;
}
