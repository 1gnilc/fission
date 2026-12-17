package com.gnilc.fission.setting;

import com.gnilc.fission.utils.DecimalRules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * 所有受支持 Setting 的权威注册表。
 */
public final class SettingKeys {
    private static final Pattern AMOUNT_PATTERN = Pattern.compile(
            "(?:0|[1-9][0-9]{0,16})(?:\\.[0-9]{1,2}0*)?");
    private static final Pattern PERCENTAGE_PATTERN = Pattern.compile(
            "(?:0|[1-9][0-9]?)(?:\\.[0-9]{1,2}0*)?");
    private static final Pattern COUNTRY_CODE_PATTERN = Pattern.compile("[A-Za-z]{2}");
    private static final Pattern STORED_COUNTRY_CODES_PATTERN = Pattern.compile(
            "\\[(?:\"[A-Z]{2}\"(?:,\"[A-Z]{2}\")*)?\\]");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");
    private static final DateTimeFormatter TIME_FORMATTER = new DateTimeFormatterBuilder()
            .appendPattern("HH:mm")
            .toFormatter(Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);

    public static final SettingKey<BigDecimal> REG_GIFT_AMOUNT = new SettingKey<>(
            "REG_GIFT_AMOUNT",
            SettingKeys::parseAmount,
            SettingKeys::formatAmount);
    public static final SettingKey<List<String>> NORMAL_REGISTRATION_COUNTRY_CODES =
            new SettingKey<>(
                    "NORMAL_REGISTRATION_COUNTRY_CODES",
                    SettingKeys::parseCountryCodes,
                    SettingKeys::formatCountryCodes);
    public static final SettingKey<String> TELEGRAM_SUPPORT_LINK = new SettingKey<>(
            "TELEGRAM_SUPPORT_LINK", SettingKeys::parseText, SettingKeys::formatText);
    public static final SettingKey<String> TELEGRAM_CHANNEL_LINK = new SettingKey<>(
            "TELEGRAM_CHANNEL_LINK", SettingKeys::parseText, SettingKeys::formatText);
    public static final SettingKey<String> TELEGRAM_BOT_LINK = new SettingKey<>(
            "TELEGRAM_BOT_LINK", SettingKeys::parseText, SettingKeys::formatText);
    public static final SettingKey<String> SUPPORT_HOURS = new SettingKey<>(
            "SUPPORT_HOURS", SettingKeys::parseText, SettingKeys::formatText);
    public static final SettingKey<String> THIRD_PARTY_SUPPORT_SCRIPT_URL = new SettingKey<>(
            "THIRD_PARTY_SUPPORT_SCRIPT_URL",
            SettingKeys::parseText,
            SettingKeys::formatText);

    public static final SettingKey<List<URI>> PAYMENT_REDIRECT_ORIGINS = new SettingKey<>(
            "PAYMENT_REDIRECT_ORIGINS",
            SettingKeys::parseOrigins,
            SettingKeys::formatOrigins);

    public static final SettingKey<BigDecimal> REFERRAL_LEVEL_REWARD_L1_RATE = percentageKey(
            "REFERRAL_LEVEL_REWARD_L1_RATE");
    public static final SettingKey<BigDecimal> REFERRAL_LEVEL_REWARD_L2_RATE = percentageKey(
            "REFERRAL_LEVEL_REWARD_L2_RATE");
    public static final SettingKey<BigDecimal> REFERRAL_LEVEL_REWARD_L3_RATE = percentageKey(
            "REFERRAL_LEVEL_REWARD_L3_RATE");

    public static final SettingKey<BigDecimal> WITHDRAWAL_FEE_RATE = percentageKey(
            "WITHDRAWAL_FEE_RATE");
    public static final SettingKey<BigDecimal> WITHDRAWAL_MIN_AMOUNT =
            positiveIntegerAmountKey("WITHDRAWAL_MIN_AMOUNT");
    public static final SettingKey<BigDecimal> WITHDRAWAL_MAX_AMOUNT =
            positiveIntegerAmountKey("WITHDRAWAL_MAX_AMOUNT");
    public static final SettingKey<Integer> WITHDRAWAL_DAILY_LIMIT = new SettingKey<>(
            "WITHDRAWAL_DAILY_LIMIT", SettingKeys::parsePositiveCount, SettingKeys::formatPositiveCount);
    public static final SettingKey<Boolean> WITHDRAWAL_SUBMISSION_WINDOW_ENABLED = booleanKey(
            "WITHDRAWAL_SUBMISSION_WINDOW_ENABLED");
    public static final SettingKey<Set<DayOfWeek>> WITHDRAWAL_SUBMISSION_WEEKDAYS = weekdaysKey(
            "WITHDRAWAL_SUBMISSION_WEEKDAYS");
    public static final SettingKey<LocalTime> WITHDRAWAL_SUBMISSION_START_TIME = timeKey(
            "WITHDRAWAL_SUBMISSION_START_TIME");
    public static final SettingKey<LocalTime> WITHDRAWAL_SUBMISSION_END_TIME = timeKey(
            "WITHDRAWAL_SUBMISSION_END_TIME");
    public static final SettingKey<ZoneId> WITHDRAWAL_SUBMISSION_TIME_ZONE = timeZoneKey(
            "WITHDRAWAL_SUBMISSION_TIME_ZONE");
    public static final SettingKey<Set<DayOfWeek>> WORK_SCHEDULE_WEEKDAYS = weekdaysKey(
            "WORK_SCHEDULE_WEEKDAYS");
    public static final SettingKey<ZoneId> WORK_SCHEDULE_TIME_ZONE = timeZoneKey(
            "WORK_SCHEDULE_TIME_ZONE");

    public static final SettingKey<BigDecimal> CASH_BONUS_AMOUNT = new SettingKey<>(
            "CASH_BONUS_AMOUNT", SettingKeys::parseAmount, SettingKeys::formatAmount);
    public static final SettingKey<Boolean> CASH_BONUS_ENABLED = booleanKey("CASH_BONUS_ENABLED");
    public static final SettingKey<Integer> CASH_BONUS_FINAL_INVITE_COUNT = new SettingKey<>(
            "CASH_BONUS_FINAL_INVITE_COUNT", SettingKeys::parsePositiveCount, SettingKeys::formatPositiveCount);
    public static final SettingKey<Integer> CASH_BONUS_FINAL_VIP_LEVEL = new SettingKey<>(
            "CASH_BONUS_FINAL_VIP_LEVEL", SettingKeys::parsePositiveCount, SettingKeys::formatPositiveCount);
    public static final SettingKey<Integer> CASH_BONUS_INVITE_COUNT = new SettingKey<>(
            "CASH_BONUS_INVITE_COUNT", SettingKeys::parsePositiveCount, SettingKeys::formatPositiveCount);
    public static final SettingKey<Integer> CASH_BONUS_INVITE_VIP_LEVEL = new SettingKey<>(
            "CASH_BONUS_INVITE_VIP_LEVEL", SettingKeys::parsePositiveCount, SettingKeys::formatPositiveCount);
    public static final SettingKey<String> CASH_BONUS_REFERRAL_TIER = new SettingKey<>(
            "CASH_BONUS_REFERRAL_TIER", SettingKeys::parseText, SettingKeys::formatText);
    public static final SettingKey<Integer> CASH_BONUS_VIP_LEVEL = new SettingKey<>(
            "CASH_BONUS_VIP_LEVEL", SettingKeys::parsePositiveCount, SettingKeys::formatPositiveCount);

    private static final Map<String, SettingKey<?>> KEYS_BY_NAME = Map.ofEntries(
            Map.entry(CASH_BONUS_AMOUNT.getName(), CASH_BONUS_AMOUNT),
            Map.entry(CASH_BONUS_ENABLED.getName(), CASH_BONUS_ENABLED),
            Map.entry(CASH_BONUS_FINAL_INVITE_COUNT.getName(), CASH_BONUS_FINAL_INVITE_COUNT),
            Map.entry(CASH_BONUS_FINAL_VIP_LEVEL.getName(), CASH_BONUS_FINAL_VIP_LEVEL),
            Map.entry(CASH_BONUS_INVITE_COUNT.getName(), CASH_BONUS_INVITE_COUNT),
            Map.entry(CASH_BONUS_INVITE_VIP_LEVEL.getName(), CASH_BONUS_INVITE_VIP_LEVEL),
            Map.entry(CASH_BONUS_REFERRAL_TIER.getName(), CASH_BONUS_REFERRAL_TIER),
            Map.entry(CASH_BONUS_VIP_LEVEL.getName(), CASH_BONUS_VIP_LEVEL),
            Map.entry(REG_GIFT_AMOUNT.getName(), REG_GIFT_AMOUNT),
            Map.entry(NORMAL_REGISTRATION_COUNTRY_CODES.getName(),
                    NORMAL_REGISTRATION_COUNTRY_CODES),
            Map.entry(TELEGRAM_SUPPORT_LINK.getName(), TELEGRAM_SUPPORT_LINK),
            Map.entry(TELEGRAM_CHANNEL_LINK.getName(), TELEGRAM_CHANNEL_LINK),
            Map.entry(TELEGRAM_BOT_LINK.getName(), TELEGRAM_BOT_LINK),
            Map.entry(SUPPORT_HOURS.getName(), SUPPORT_HOURS),
            Map.entry(THIRD_PARTY_SUPPORT_SCRIPT_URL.getName(),
                    THIRD_PARTY_SUPPORT_SCRIPT_URL),
            Map.entry(PAYMENT_REDIRECT_ORIGINS.getName(), PAYMENT_REDIRECT_ORIGINS),
            Map.entry(REFERRAL_LEVEL_REWARD_L1_RATE.getName(), REFERRAL_LEVEL_REWARD_L1_RATE),
            Map.entry(REFERRAL_LEVEL_REWARD_L2_RATE.getName(), REFERRAL_LEVEL_REWARD_L2_RATE),
            Map.entry(REFERRAL_LEVEL_REWARD_L3_RATE.getName(), REFERRAL_LEVEL_REWARD_L3_RATE),
            Map.entry(WITHDRAWAL_FEE_RATE.getName(), WITHDRAWAL_FEE_RATE),
            Map.entry(WITHDRAWAL_DAILY_LIMIT.getName(), WITHDRAWAL_DAILY_LIMIT),
            Map.entry(WITHDRAWAL_MIN_AMOUNT.getName(), WITHDRAWAL_MIN_AMOUNT),
            Map.entry(WITHDRAWAL_MAX_AMOUNT.getName(), WITHDRAWAL_MAX_AMOUNT),
            Map.entry(WITHDRAWAL_SUBMISSION_WINDOW_ENABLED.getName(),
                    WITHDRAWAL_SUBMISSION_WINDOW_ENABLED),
            Map.entry(WITHDRAWAL_SUBMISSION_WEEKDAYS.getName(),
                    WITHDRAWAL_SUBMISSION_WEEKDAYS),
            Map.entry(WITHDRAWAL_SUBMISSION_START_TIME.getName(),
                    WITHDRAWAL_SUBMISSION_START_TIME),
            Map.entry(WITHDRAWAL_SUBMISSION_END_TIME.getName(),
                    WITHDRAWAL_SUBMISSION_END_TIME),
            Map.entry(WITHDRAWAL_SUBMISSION_TIME_ZONE.getName(),
                    WITHDRAWAL_SUBMISSION_TIME_ZONE),
            Map.entry(WORK_SCHEDULE_WEEKDAYS.getName(), WORK_SCHEDULE_WEEKDAYS),
            Map.entry(WORK_SCHEDULE_TIME_ZONE.getName(), WORK_SCHEDULE_TIME_ZONE));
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
        if (value == null || value.signum() < 0
                || !DecimalRules.hasAtMostTwoDecimalPlaces(value)
                || value.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Invalid Setting amount");
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static List<String> parseCountryCodes(String value) {
        if (value == null || !STORED_COUNTRY_CODES_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid registration country codes");
        }
        if ("[]".equals(value)) {
            return List.of();
        }
        String[] items = value.substring(2, value.length() - 2).split("\",\"");
        List<String> result = new ArrayList<>(items.length);
        String previous = null;
        for (String item : items) {
            if (previous != null && previous.compareTo(item) >= 0) {
                throw new IllegalArgumentException("Invalid registration country codes");
            }
            result.add(item);
            previous = item;
        }
        return List.copyOf(result);
    }

    private static String formatCountryCodes(List<String> values) {
        if (values == null) {
            throw new IllegalArgumentException("Invalid registration country codes");
        }
        Set<String> uniqueValues = new TreeSet<>();
        for (String value : values) {
            if (value == null || !COUNTRY_CODE_PATTERN.matcher(value).matches()) {
                throw new IllegalArgumentException("Invalid registration country codes");
            }
            uniqueValues.add(value.toUpperCase(Locale.ROOT));
        }
        return uniqueValues.isEmpty()
                ? "[]"
                : "[\"" + String.join("\",\"", uniqueValues) + "\"]";
    }

    /** 创建只接受正整数数值并规范输出为整数的金额 Setting。 */
    private static SettingKey<BigDecimal> positiveIntegerAmountKey(String name) {
        return new SettingKey<>(
                name,
                SettingKeys::parsePositiveIntegerAmount,
                SettingKeys::formatPositiveIntegerAmount);
    }

    private static BigDecimal parsePositiveIntegerAmount(String value) {
        if (value == null || !AMOUNT_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid Setting amount");
        }
        return validatePositiveIntegerAmount(new BigDecimal(value));
    }

    private static String formatPositiveIntegerAmount(BigDecimal value) {
        return validatePositiveIntegerAmount(value).toPlainString();
    }

    private static BigDecimal validatePositiveIntegerAmount(BigDecimal value) {
        if (!DecimalRules.isPositiveInteger(value)
                || value.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Invalid Setting amount");
        }
        return DecimalRules.normalizePositiveInteger(value);
    }

    private static Integer parsePositiveCount(String value) {
        if (value == null || !value.matches("[1-9][0-9]*")) {
            throw new IllegalArgumentException("Invalid Setting count");
        }
        return Integer.valueOf(value);
    }

    private static String formatPositiveCount(Integer value) {
        if (value == null || value < 1) {
            throw new IllegalArgumentException("Invalid Setting count");
        }
        return value.toString();
    }

    private static SettingKey<BigDecimal> percentageKey(String name) {
        return new SettingKey<>(name,
                SettingKeys::parsePercentage,
                SettingKeys::formatPercentage);
    }

    private static BigDecimal parsePercentage(String value) {
        if (value == null || !PERCENTAGE_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid Setting percentage");
        }
        return validatePercentage(new BigDecimal(value));
    }

    private static String formatPercentage(BigDecimal value) {
        return validatePercentage(value).toPlainString();
    }

    private static BigDecimal validatePercentage(BigDecimal value) {
        if (value == null || value.signum() < 0
                || value.compareTo(new BigDecimal("100.00")) >= 0
                || !DecimalRules.hasAtMostTwoDecimalPlaces(value)) {
            throw new IllegalArgumentException("Invalid Setting percentage");
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static SettingKey<LocalTime> timeKey(String name) {
        return new SettingKey<>(name, SettingKeys::parseTime, SettingKeys::formatTime);
    }

    private static SettingKey<Boolean> booleanKey(String name) {
        return new SettingKey<>(name, SettingKeys::parseBoolean, SettingKeys::formatBoolean);
    }

    private static Boolean parseBoolean(String value) {
        if (!"true".equals(value) && !"false".equals(value)) {
            throw new IllegalArgumentException("Invalid Setting boolean");
        }
        return Boolean.valueOf(value);
    }

    private static String formatBoolean(Boolean value) {
        if (value == null) {
            throw new IllegalArgumentException("Invalid Setting boolean");
        }
        return value.toString();
    }

    private static SettingKey<Set<DayOfWeek>> weekdaysKey(String name) {
        return new SettingKey<>(name, SettingKeys::parseWeekdays, SettingKeys::formatWeekdays);
    }

    private static Set<DayOfWeek> parseWeekdays(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Invalid Setting weekdays");
        }
        EnumSet<DayOfWeek> weekdays = EnumSet.noneOf(DayOfWeek.class);
        if (value.isEmpty()) {
            return weekdays;
        }
        for (String item : value.split(",", -1)) {
            try {
                if (!weekdays.add(DayOfWeek.valueOf(item))) {
                    throw new IllegalArgumentException("Duplicate Setting weekday");
                }
            } catch (RuntimeException exception) {
                throw new IllegalArgumentException("Invalid Setting weekdays", exception);
            }
        }
        return weekdays;
    }

    private static String formatWeekdays(Set<DayOfWeek> weekdays) {
        if (weekdays == null || weekdays.stream().anyMatch(value -> value == null)) {
            throw new IllegalArgumentException("Invalid Setting weekdays");
        }
        List<String> values = new ArrayList<>();
        for (DayOfWeek weekday : DayOfWeek.values()) {
            if (weekdays.contains(weekday)) {
                values.add(weekday.name());
            }
        }
        return String.join(",", values);
    }

    private static SettingKey<ZoneId> timeZoneKey(String name) {
        return new SettingKey<>(name, SettingKeys::parseTimeZone, SettingKeys::formatTimeZone);
    }

    private static ZoneId parseTimeZone(String value) {
        if (value == null || !ZoneId.getAvailableZoneIds().contains(value)) {
            throw new IllegalArgumentException("Invalid Setting time zone");
        }
        return ZoneId.of(value);
    }

    private static String formatTimeZone(ZoneId value) {
        if (value == null || !ZoneId.getAvailableZoneIds().contains(value.getId())) {
            throw new IllegalArgumentException("Invalid Setting time zone");
        }
        return value.getId();
    }

    private static LocalTime parseTime(String value) {
        if (value == null || !value.matches("[0-9]{2}:[0-9]{2}")) {
            throw new IllegalArgumentException("Invalid Setting time");
        }
        try {
            return LocalTime.parse(value, TIME_FORMATTER);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Invalid Setting time", exception);
        }
    }

    private static String formatTime(LocalTime value) {
        if (value == null || value.getSecond() != 0 || value.getNano() != 0) {
            throw new IllegalArgumentException("Invalid Setting time");
        }
        return TIME_FORMATTER.format(value);
    }

    private static List<URI> parseOrigins(String value) {
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("Invalid redirect origins");
        }
        String[] values = value.split(",", -1);
        List<URI> origins = new ArrayList<>(values.length);
        Set<String> canonicalValues = new HashSet<>();
        for (String item : values) {
            URI origin = canonicalOrigin(item);
            String canonical = origin.toString();
            int fragmentStart = item.indexOf('#');
            String comparable = fragmentStart < 0
                    ? item : item.substring(0, fragmentStart);
            if (!canonical.equals(comparable)) {
                throw new IllegalArgumentException("Non-canonical redirect origin");
            }
            if (!canonicalValues.add(canonical)) {
                throw new IllegalArgumentException("Duplicate redirect origin");
            }
            origins.add(origin);
        }
        return List.copyOf(origins);
    }

    private static String formatOrigins(List<URI> origins) {
        if (origins == null || origins.isEmpty()) {
            throw new IllegalArgumentException("Invalid redirect origins");
        }
        List<String> values = new ArrayList<>(origins.size());
        Set<String> uniqueValues = new HashSet<>();
        for (URI origin : origins) {
            URI canonicalOrigin = canonicalOrigin(origin == null ? "" : origin.toString());
            String value = canonicalOrigin.toString();
            if (!uniqueValues.add(value)) {
                throw new IllegalArgumentException("Duplicate redirect origin");
            }
            values.add(value);
        }
        return String.join(",", values);
    }

    private static URI canonicalOrigin(String value) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme() == null
                    ? null : uri.getScheme().toLowerCase(Locale.ROOT);
            String host = uri.getHost() == null
                    ? null : uri.getHost().toLowerCase(Locale.ROOT);
            boolean http = "http".equals(scheme);
            boolean https = "https".equals(scheme);
            boolean loopback = "localhost".equals(host) || "127.0.0.1".equals(host);
            String path = uri.getRawPath();
            if ((!https && !(http && loopback))
                    || host == null
                    || uri.getRawUserInfo() != null
                    || uri.getRawQuery() != null
                    || (path != null && !path.isEmpty() && !"/".equals(path))) {
                throw new IllegalArgumentException("Invalid redirect origin");
            }
            int port = uri.getPort();
            if ((https && port == 443) || (http && port == 80)) {
                port = -1;
            }
            return new URI(scheme, null, host, port, null, null, null);
        } catch (URISyntaxException exception) {
            throw new IllegalArgumentException("Invalid redirect origin", exception);
        }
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
