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

/** 提现申请允许时间，由后台配置的星期、时段和时区共同定义。 */
@Value
public class WithdrawalSubmissionWindow {
    boolean enabled;
    Set<DayOfWeek> allowedWeekdays;
    LocalTime startTime;
    LocalTime endTime;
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
