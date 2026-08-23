package com.gnilc.fission.market.entity.vo;

import lombok.Data;

import java.time.DayOfWeek;
import java.util.Set;

/** Mobile 可理解的 Work Schedule 配置，不暴露后台时区。 */
@Data
public class WorkConfigVo {
    private Set<DayOfWeek> allowedWeekdays;
    private boolean workAllowed;
}
