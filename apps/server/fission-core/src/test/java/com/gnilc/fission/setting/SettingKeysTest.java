package com.gnilc.fission.setting;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URI;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class SettingKeysTest {

    @Test
    void regGiftAmountOwnsCanonicalParsingAndFormatting() {
        SettingKey<BigDecimal> key = SettingKeys.REG_GIFT_AMOUNT;

        assertThat(key.parse("25")).isEqualByComparingTo("25.00");
        assertThat(key.parse("25.0")).isEqualByComparingTo("25.00");
        assertThat(key.parse("1.2")).isEqualByComparingTo("1.20");
        assertThat(key.parse("25.11")).isEqualByComparingTo("25.11");
        assertThat(key.parse("25.110000")).isEqualByComparingTo("25.11");
        assertThat(key.parse("1000000.1")).isEqualByComparingTo("1000000.10");
        assertThat(key.format(new BigDecimal("12"))).isEqualTo("12.00");
        assertThat(key.format(BigDecimal.ZERO)).isEqualTo("0.00");
    }

    @Test
    void regGiftAmountRejectsInvalidStoredAndInputValues() {
        SettingKey<BigDecimal> key = SettingKeys.REG_GIFT_AMOUNT;

        assertThatIllegalArgumentException().isThrownBy(() -> key.parse("-0.01"));
        assertThatIllegalArgumentException().isThrownBy(() -> key.parse("1.001"));
        assertThatIllegalArgumentException().isThrownBy(() -> key.parse(" "));
        assertThatIllegalArgumentException().isThrownBy(
                () -> key.format(new BigDecimal("1.001")));
    }

    @Test
    void normalRegistrationCountryCodesNormalizeAsciiCodesAndRejectInvalidStorage() {
        SettingKey<List<String>> key = SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES;

        assertThat(key.format(List.of("us", "NG", "Us")))
                .isEqualTo("[\"NG\",\"US\"]");
        assertThat(key.parse("[\"NG\",\"US\"]")).containsExactly("NG", "US");
        assertThat(key.parse("[]")).isEmpty();
        assertThatIllegalArgumentException().isThrownBy(() -> key.parse("[\"ng\"]"));
        assertThatIllegalArgumentException().isThrownBy(
                () -> key.parse("[\"US\",\"NG\"]"));
        assertThatIllegalArgumentException().isThrownBy(
                () -> key.parse("[\"NG\",\"NG\"]"));
        assertThatIllegalArgumentException().isThrownBy(
                () -> key.format(List.of("NGA")));
        assertThatIllegalArgumentException().isThrownBy(
                () -> key.format(List.of("中国")));
    }

    @Test
    void builtInSettingKeysOwnTheirCanonicalNames() {
        assertThat(SettingKeys.find("REG_GIFT_AMOUNT"))
                .containsSame(SettingKeys.REG_GIFT_AMOUNT);
        assertThat(SettingKeys.find("NORMAL_REGISTRATION_COUNTRY_CODES"))
                .containsSame(SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES);
        assertThat(SettingKeys.find("TELEGRAM_SUPPORT_LINK"))
                .containsSame(SettingKeys.TELEGRAM_SUPPORT_LINK);
        assertThat(SettingKeys.find("TELEGRAM_CHANNEL_LINK"))
                .containsSame(SettingKeys.TELEGRAM_CHANNEL_LINK);
        assertThat(SettingKeys.find("TELEGRAM_BOT_LINK"))
                .containsSame(SettingKeys.TELEGRAM_BOT_LINK);
        assertThat(SettingKeys.find("SUPPORT_HOURS"))
                .containsSame(SettingKeys.SUPPORT_HOURS);
        assertThat(SettingKeys.find("THIRD_PARTY_SUPPORT_SCRIPT_URL"))
                .containsSame(SettingKeys.THIRD_PARTY_SUPPORT_SCRIPT_URL);
        assertThat(SettingKeys.find("reg_gift_amount")).isEmpty();
        assertThat(SettingKeys.find("UNKNOWN")).isEmpty();
        assertThat(SettingKeys.names()).containsExactlyInAnyOrder(
                "CASH_BONUS_AMOUNT",
                "CASH_BONUS_ENABLED",
                "CASH_BONUS_FINAL_INVITE_COUNT",
                "CASH_BONUS_FINAL_VIP_LEVEL",
                "CASH_BONUS_INVITE_COUNT",
                "CASH_BONUS_INVITE_VIP_LEVEL",
                "CASH_BONUS_REFERRAL_TIER",
                "CASH_BONUS_VIP_LEVEL",
                "REG_GIFT_AMOUNT",
                "NORMAL_REGISTRATION_COUNTRY_CODES",
                "TELEGRAM_SUPPORT_LINK",
                "TELEGRAM_CHANNEL_LINK",
                "TELEGRAM_BOT_LINK",
                "SUPPORT_HOURS",
                "THIRD_PARTY_SUPPORT_SCRIPT_URL",
                "PAYMENT_REDIRECT_ORIGINS",
                "REFERRAL_LEVEL_REWARD_L1_RATE",
                "REFERRAL_LEVEL_REWARD_L2_RATE",
                "REFERRAL_LEVEL_REWARD_L3_RATE",
                "WITHDRAWAL_DAILY_LIMIT",
                "WITHDRAWAL_FEE_RATE",
                "WITHDRAWAL_MIN_AMOUNT",
                "WITHDRAWAL_MAX_AMOUNT",
                "WITHDRAWAL_SUBMISSION_WINDOW_ENABLED",
                "WITHDRAWAL_SUBMISSION_WEEKDAYS",
                "WITHDRAWAL_SUBMISSION_START_TIME",
                "WITHDRAWAL_SUBMISSION_END_TIME",
                "WITHDRAWAL_SUBMISSION_TIME_ZONE",
                "WORK_SCHEDULE_WEEKDAYS",
                "WORK_SCHEDULE_TIME_ZONE");
    }

    @Test
    void paymentRedirectOriginsOwnCanonicalParsingAndFormatting() {
        SettingKey<List<URI>> key = SettingKeys.PAYMENT_REDIRECT_ORIGINS;

        assertThat(key.format(key.parse(
                "https://mobile.example.com,http://localhost:6088")))
                .isEqualTo("https://mobile.example.com,http://localhost:6088");
        assertThat(key.format(key.parse(
                "https://mobile.example.com#/deposit")))
                .isEqualTo("https://mobile.example.com");
        assertThatIllegalArgumentException().isThrownBy(
                () -> key.parse("https://Mobile.Example.com:443,http://localhost:6088"));
        assertThatIllegalArgumentException().isThrownBy(
                () -> key.parse("https://mobile.example.com/path"));
        assertThatIllegalArgumentException().isThrownBy(
                () -> key.parse("https://mobile.example.com,https://MOBILE.example.com"));
        assertThatIllegalArgumentException().isThrownBy(
                () -> key.parse("http://mobile.example.com"));
    }

    @Test
    void referralLevelRatesAcceptAtMostTwoMeaningfulDecimalPlaces() {
        assertThat(SettingKeys.REFERRAL_LEVEL_REWARD_L1_RATE.parse("25"))
                .isEqualByComparingTo("25.00");
        assertThat(SettingKeys.REFERRAL_LEVEL_REWARD_L1_RATE.parse("25.1"))
                .isEqualByComparingTo("25.10");
        assertThat(SettingKeys.REFERRAL_LEVEL_REWARD_L1_RATE.parse("25.11"))
                .isEqualByComparingTo("25.11");
        assertThat(SettingKeys.REFERRAL_LEVEL_REWARD_L1_RATE.parse("25.110000"))
                .isEqualByComparingTo("25.11");
        assertThat(SettingKeys.REFERRAL_LEVEL_REWARD_L2_RATE.format(new BigDecimal("2")))
                .isEqualTo("2.00");
        assertThatIllegalArgumentException().isThrownBy(
                () -> SettingKeys.REFERRAL_LEVEL_REWARD_L3_RATE.parse("25.111"));
        assertThatIllegalArgumentException().isThrownBy(
                () -> SettingKeys.REFERRAL_LEVEL_REWARD_L3_RATE.parse("100.00"));
        assertThat(SettingKeys.names()).contains(
                "REFERRAL_LEVEL_REWARD_L1_RATE",
                "REFERRAL_LEVEL_REWARD_L2_RATE",
                "REFERRAL_LEVEL_REWARD_L3_RATE");
    }

    @Test
    void scheduleKeysOwnCanonicalWeekdaysTimesAndTimeZones() {
        assertThat(SettingKeys.WITHDRAWAL_FEE_RATE.parse("0.00"))
                .isEqualByComparingTo("0.00");
        assertThat(SettingKeys.WITHDRAWAL_MIN_AMOUNT.parse("1000.00"))
                .isEqualTo(new BigDecimal("1000"));
        assertThat(SettingKeys.WITHDRAWAL_MIN_AMOUNT.format(
                new BigDecimal("1000.00"))).isEqualTo("1000");
        assertThatIllegalArgumentException().isThrownBy(
                () -> SettingKeys.WITHDRAWAL_MIN_AMOUNT.parse("1000.01"));
        assertThat(SettingKeys.WITHDRAWAL_SUBMISSION_WINDOW_ENABLED.parse("true"))
                .isTrue();
        assertThat(SettingKeys.WITHDRAWAL_SUBMISSION_START_TIME.parse("09:00"))
                .isEqualTo(LocalTime.of(9, 0));
        assertThat(SettingKeys.WITHDRAWAL_SUBMISSION_END_TIME.format(
                LocalTime.of(12, 0))).isEqualTo("12:00");
        assertThat(SettingKeys.WITHDRAWAL_SUBMISSION_WEEKDAYS.parse(
                "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY"))
                .isEqualTo(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY));
        assertThat(SettingKeys.WORK_SCHEDULE_WEEKDAYS.format(Set.of(
                DayOfWeek.SATURDAY,
                DayOfWeek.MONDAY)))
                .isEqualTo("MONDAY,SATURDAY");
        assertThat(SettingKeys.WORK_SCHEDULE_WEEKDAYS.parse(""))
                .isEqualTo(EnumSet.noneOf(DayOfWeek.class));
        assertThat(SettingKeys.WORK_SCHEDULE_TIME_ZONE.parse("Africa/Lagos"))
                .isEqualTo(ZoneId.of("Africa/Lagos"));
        assertThatIllegalArgumentException().isThrownBy(
                () -> SettingKeys.WITHDRAWAL_SUBMISSION_START_TIME.parse("9:00"));
        assertThatIllegalArgumentException().isThrownBy(
                () -> SettingKeys.WITHDRAWAL_SUBMISSION_WEEKDAYS.parse("MONDAY,MONDAY"));
        assertThatIllegalArgumentException().isThrownBy(
                () -> SettingKeys.WORK_SCHEDULE_TIME_ZONE.parse("+01:00"));
    }
}
