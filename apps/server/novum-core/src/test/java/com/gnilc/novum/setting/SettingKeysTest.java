package com.gnilc.novum.setting;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class SettingKeysTest {

    @Test
    void regGiftAmountOwnsCanonicalParsingAndFormatting() {
        SettingKey<BigDecimal> key = SettingKeys.REG_GIFT_AMOUNT;

        assertThat(key.parse("1.2")).isEqualByComparingTo("1.20");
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
    void registryIsTheOnlySupportedNameSource() {
        assertThat(SettingKeys.find("REG_GIFT_AMOUNT"))
                .containsSame(SettingKeys.REG_GIFT_AMOUNT);
        assertThat(SettingKeys.find("TELEGRAM_SUPPORT_LINK"))
                .containsSame(SettingKeys.TELEGRAM_SUPPORT_LINK);
        assertThat(SettingKeys.find("TELEGRAM_CHANNEL_LINK"))
                .containsSame(SettingKeys.TELEGRAM_CHANNEL_LINK);
        assertThat(SettingKeys.find("SUPPORT_HOURS"))
                .containsSame(SettingKeys.SUPPORT_HOURS);
        assertThat(SettingKeys.find("reg_gift_amount")).isEmpty();
        assertThat(SettingKeys.find("UNKNOWN")).isEmpty();
        assertThat(SettingKeys.names()).containsExactlyInAnyOrder(
                "REG_GIFT_AMOUNT",
                "TELEGRAM_SUPPORT_LINK",
                "TELEGRAM_CHANNEL_LINK",
                "SUPPORT_HOURS");
    }
}
