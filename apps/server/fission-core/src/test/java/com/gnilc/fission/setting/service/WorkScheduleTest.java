package com.gnilc.fission.setting.service;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

/** 以固定时间点验证工作配置时区的日界线、空星期暂停和自然日订单到期零点。 */
class WorkScheduleTest {

    private static final ZoneId LAGOS = ZoneId.of("Africa/Lagos");

    @Test
    void configuredTimeZoneDefinesWorkDateAndAllowsAdjacentCalendarDays() {
        WorkSchedule schedule = new WorkSchedule(
                EnumSet.allOf(DayOfWeek.class),
                LAGOS);
        Instant beforeMidnight = java.time.LocalDateTime.parse("2026-08-17T23:58:00")
                .atZone(LAGOS)
                .toInstant();
        Instant afterMidnight = java.time.LocalDateTime.parse("2026-08-18T00:01:00")
                .atZone(LAGOS)
                .toInstant();

        assertThat(schedule.getWorkDate(beforeMidnight))
                .isEqualTo(LocalDate.parse("2026-08-17"));
        assertThat(schedule.getWorkDate(afterMidnight))
                .isEqualTo(LocalDate.parse("2026-08-18"));
        assertThat(schedule.isWorkAllowed(beforeMidnight)).isTrue();
        assertThat(schedule.isWorkAllowed(afterMidnight)).isTrue();
    }

    @Test
    void emptyAllowedWeekdaysPausesAllWork() {
        WorkSchedule schedule = new WorkSchedule(
                EnumSet.noneOf(DayOfWeek.class),
                LAGOS);

        assertThat(schedule.isWorkAllowed(Instant.parse("2026-08-17T10:00:00Z")))
                .isFalse();
    }

    @Test
    void orderExpiryUsesConfiguredLocalMidnightAfterContinuousPeriod() {
        WorkSchedule schedule = new WorkSchedule(
                EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.SATURDAY),
                ZoneId.of("America/New_York"));
        Instant purchase = Instant.parse("2026-03-07T16:00:00Z");

        assertThat(schedule.resolveOrderEndTime(purchase, 2))
                .isEqualTo(Instant.parse("2026-03-09T04:00:00Z"));
    }
}
