package com.gnilc.fission.setting.entity.vo;

import lombok.Data;

import java.time.DayOfWeek;
import java.util.Set;

/** Work Setting 聚合输出。 */
@Data
public class WorkSettingVo {
    private Set<DayOfWeek> allowedWeekdays;
    private String timeZone;
}
