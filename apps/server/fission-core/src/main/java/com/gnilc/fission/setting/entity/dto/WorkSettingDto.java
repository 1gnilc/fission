package com.gnilc.fission.setting.entity.dto;

import lombok.Data;

import java.time.DayOfWeek;
import java.util.Set;

/** 工作星期与工作时区的原子更新输入。 */
@Data
public class WorkSettingDto {
    /** 允许领取工作收益的星期集合，空集合表示暂停工作。 */
    private Set<DayOfWeek> allowedWeekdays;
    /** 工作日历采用的 IANA 时区标识，决定工作日期及新订单到期时间。 */
    private String timeZone;
}
