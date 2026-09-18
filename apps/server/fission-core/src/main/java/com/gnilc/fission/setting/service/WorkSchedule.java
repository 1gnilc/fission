package com.gnilc.fission.setting.service;

import lombok.Value;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/** 工作星期与时区组成的不可变工作日历。 */
@Value
public class WorkSchedule {
    /** 允许领取工作收益的星期集合，空集合表示暂停工作。 */
    Set<DayOfWeek> allowedWeekdays;
    /** 工作日历采用的 IANA 时区标识，决定工作日期及新订单到期时间。 */
    ZoneId timeZone;

    public WorkSchedule(Set<DayOfWeek> allowedWeekdays, ZoneId timeZone) {
        Set<DayOfWeek> requiredWeekdays = Objects.requireNonNull(allowedWeekdays);
        EnumSet<DayOfWeek> weekdays = requiredWeekdays.isEmpty()
                ? EnumSet.noneOf(DayOfWeek.class)
                : EnumSet.copyOf(requiredWeekdays);
        this.allowedWeekdays = Collections.unmodifiableSet(weekdays);
        this.timeZone = Objects.requireNonNull(timeZone);
    }

    /** 返回指定 UTC 时间点对应的配置时区日历日。 */
    public LocalDate getWorkDate(Instant instant) {
        return instant.atZone(timeZone).toLocalDate();
    }

    /** 判断指定 UTC 时间点所在的配置日历日是否允许工作。 */
    public boolean isWorkAllowed(Instant instant) {
        return allowedWeekdays.contains(instant.atZone(timeZone).getDayOfWeek());
    }

    /** 按购买日和连续自然日周期计算订单的 UTC 到期时间点。 */
    public Instant resolveOrderEndTime(Instant purchaseTime, int periodDays) {
        return getWorkDate(purchaseTime)
                .plusDays(periodDays)
                .atStartOfDay(timeZone)
                .toInstant();
    }
}
