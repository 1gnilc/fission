package com.gnilc.novum.setting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 所有受支持 Setting 的权威注册表。
 */
public final class SettingKeys {
    private static final Pattern AMOUNT_PATTERN = Pattern.compile("(?:0|[1-9][0-9]{0,16})(?:\\.[0-9]{1,2})?");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");

    public static final SettingKey<BigDecimal> REG_GIFT_AMOUNT = new SettingKey<>(
            "REG_GIFT_AMOUNT",
            SettingKeys::parseAmount,
            SettingKeys::formatAmount);
    public static final SettingKey<String> TELEGRAM_SUPPORT_LINK = new SettingKey<>(
            "TELEGRAM_SUPPORT_LINK", SettingKeys::parseText, SettingKeys::formatText);
    public static final SettingKey<String> TELEGRAM_CHANNEL_LINK = new SettingKey<>(
            "TELEGRAM_CHANNEL_LINK", SettingKeys::parseText, SettingKeys::formatText);
    public static final SettingKey<String> SUPPORT_HOURS = new SettingKey<>(
            "SUPPORT_HOURS", SettingKeys::parseText, SettingKeys::formatText);

    private static final Map<String, SettingKey<?>> KEYS_BY_NAME = Map.of(
            REG_GIFT_AMOUNT.getName(), REG_GIFT_AMOUNT,
            TELEGRAM_SUPPORT_LINK.getName(), TELEGRAM_SUPPORT_LINK,
            TELEGRAM_CHANNEL_LINK.getName(), TELEGRAM_CHANNEL_LINK,
            SUPPORT_HOURS.getName(), SUPPORT_HOURS);
    private static final List<String> NAMES = List.copyOf(KEYS_BY_NAME.keySet());

    /** 禁止实例化 Setting 注册表。 */
    private SettingKeys() {
    }

    /** 按名称查找已注册的 typed Setting。 */
    public static Optional<SettingKey<?>> find(String name) {
        return Optional.ofNullable(KEYS_BY_NAME.get(name));
    }

    /** 返回全部已注册 Setting 名称。 */
    public static List<String> names() {
        return NAMES;
    }

    /** 解析金额 Setting 字符串。 */
    private static BigDecimal parseAmount(String value) {
        if (value == null || !AMOUNT_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid Setting amount");
        }
        return validateAmount(new BigDecimal(value));
    }

    /** 格式化金额 Setting 业务值。 */
    private static String formatAmount(BigDecimal value) {
        return validateAmount(value).toPlainString();
    }

    /** 校验并规范化金额 Setting 业务值。 */
    private static BigDecimal validateAmount(BigDecimal value) {
        if (value == null || value.signum() < 0 || value.scale() > 2
                || value.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Invalid Setting amount");
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static String parseText(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Invalid Setting text");
        }
        return value;
    }

    private static String formatText(String value) {
        return parseText(value);
    }
}
