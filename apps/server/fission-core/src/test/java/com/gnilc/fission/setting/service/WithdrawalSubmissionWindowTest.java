package com.gnilc.fission.setting.service;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 验证提现独立时区的星期和左闭右开时段，关闭限制时放行但启用配置必须完整。 */
class WithdrawalSubmissionWindowTest {

    private static final ZoneId LAGOS = ZoneId.of("Africa/Lagos");

    @Test
    void enabledWindowUsesConfiguredWeekdaysAndHalfOpenTimeRange() {
        WithdrawalSubmissionWindow window = new WithdrawalSubmissionWindow(
                true,
                EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                LocalTime.of(9, 0),
                LocalTime.of(12, 0),
                LAGOS);

        assertThat(window.isSubmissionAllowed(instant("2026-08-17T09:00:00"))).isTrue();
        assertThat(window.isSubmissionAllowed(instant("2026-08-17T11:59:59"))).isTrue();
        assertThat(window.isSubmissionAllowed(instant("2026-08-17T12:00:00"))).isFalse();
        assertThat(window.isSubmissionAllowed(instant("2026-08-16T10:00:00"))).isFalse();
    }

    @Test
    void disabledWindowAllowsEveryInstant() {
        WithdrawalSubmissionWindow window = new WithdrawalSubmissionWindow(
                false,
                EnumSet.noneOf(DayOfWeek.class),
                LocalTime.of(9, 0),
                LocalTime.of(12, 0),
                LAGOS);

        assertThat(window.isSubmissionAllowed(instant("2026-08-16T03:00:00"))).isTrue();
    }

    @Test
    void enabledWindowRejectsAnIncompleteOrEmptySchedule() {
        assertThatThrownBy(() -> new WithdrawalSubmissionWindow(
                true,
                EnumSet.noneOf(DayOfWeek.class),
                LocalTime.of(9, 0),
                LocalTime.of(12, 0),
                LAGOS))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WithdrawalSubmissionWindow(
                true,
                EnumSet.of(DayOfWeek.MONDAY),
                LocalTime.NOON,
                LocalTime.NOON,
                LAGOS))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private Instant instant(String localDateTime) {
        return java.time.LocalDateTime.parse(localDateTime).atZone(LAGOS).toInstant();
    }
}
