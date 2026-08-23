package com.gnilc.fission.setting.entity.dto;

import lombok.Data;

import java.time.DayOfWeek;
import java.util.Set;

/** Work Setting 聚合写入输入。 */
@Data
public class WorkSettingDto {
    private Set<DayOfWeek> allowedWeekdays;
    private String timeZone;
}
