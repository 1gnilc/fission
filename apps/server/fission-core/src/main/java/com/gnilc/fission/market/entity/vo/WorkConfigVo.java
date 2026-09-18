package com.gnilc.fission.market.entity.vo;

import lombok.Data;

import java.time.DayOfWeek;
import java.util.Set;

/** 客户侧工作星期配置及服务器当前是否允许工作，不暴露后台时区。 */
@Data
public class WorkConfigVo {
    /** 允许领取工作收益的星期集合，空集合表示暂停工作。 */
    private Set<DayOfWeek> allowedWeekdays;
    /** 服务器当前时刻在工作配置时区内是否属于允许工作的星期。 */
    private boolean workAllowed;
}
