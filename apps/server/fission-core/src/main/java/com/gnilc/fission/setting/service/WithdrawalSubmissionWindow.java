package com.gnilc.fission.setting.service;

import lombok.Value;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/** 使用独立配置时区、星期和日内时段判定的提现申请时间限制。 */
@Value
public class WithdrawalSubmissionWindow {
    /** 是否启用时间限制；false 时任何时刻均允许提交。 */
    boolean enabled;
    /** 配置时区内允许提交的星期集合；启用限制时非空，构造后不可修改。 */
    Set<DayOfWeek> allowedWeekdays;
    /** 配置时区内的日内开始时间，包含此时刻。 */
    LocalTime startTime;
    /** 配置时区内的日内结束时间，不包含此时刻；启用限制时必须晚于开始时间。 */
    LocalTime endTime;
    /** 提现申请时间限制使用的独立 IANA 时区。 */
    ZoneId timeZone;

    public WithdrawalSubmissionWindow(
            boolean enabled,
            Set<DayOfWeek> allowedWeekdays,
            LocalTime startTime,
            LocalTime endTime,
            ZoneId timeZone) {
        Set<DayOfWeek> requiredWeekdays = Objects.requireNonNull(allowedWeekdays);
        EnumSet<DayOfWeek> weekdays = requiredWeekdays.isEmpty()
                ? EnumSet.noneOf(DayOfWeek.class)
                : EnumSet.copyOf(requiredWeekdays);
        this.enabled = enabled;
        this.allowedWeekdays = Collections.unmodifiableSet(weekdays);
        this.startTime = Objects.requireNonNull(startTime);
        this.endTime = Objects.requireNonNull(endTime);
        this.timeZone = Objects.requireNonNull(timeZone);
        if (enabled && (weekdays.isEmpty() || !startTime.isBefore(endTime))) {
            throw new IllegalArgumentException("Invalid Withdrawal Submission Window");
        }
    }

    /** 判断指定 UTC 时间点是否允许提交提现申请。 */
    public boolean isSubmissionAllowed(Instant instant) {
        if (!enabled) {
            return true;
        }
        ZonedDateTime localTime = instant.atZone(timeZone);
        LocalTime time = localTime.toLocalTime();
        return allowedWeekdays.contains(localTime.getDayOfWeek())
                && !time.isBefore(startTime)
                && time.isBefore(endTime);
    }
}
