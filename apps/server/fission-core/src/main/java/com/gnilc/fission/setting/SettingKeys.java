package com.gnilc.fission.setting;

import com.gnilc.common.utils.DecimalUtils;


import java.math.BigDecimal;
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

/** 所有受支持运行时业务配置的权威注册表，集中维护业务类型及持久化表示。 */
public final class SettingKeys {
    /** 非负普通十进制金额文本格式，整数最多十七位，最多两位有效小数，允许小数末尾补零。 */
    private static final Pattern AMOUNT_PATTERN = Pattern.compile(
            "(?:0|[1-9][0-9]{0,16})(?:\\.[0-9]{1,2}0*)?");
    /** 小于 100 的非负百分比文本格式，最多两位有效小数，允许小数末尾补零。 */
    private static final Pattern PERCENTAGE_PATTERN = Pattern.compile(
            "(?:0|[1-9][0-9]?)(?:\\.[0-9]{1,2}0*)?");
    /** 两位英文字母国家或地区代码的输入格式，不区分大小写。 */
    private static final Pattern COUNTRY_CODE_PATTERN = Pattern.compile("[A-Za-z]{2}");
    /** 已规范化地区代码集合的 JSON 文本格式，代码必须大写。 */
    private static final Pattern STORED_COUNTRY_CODES_PATTERN = Pattern.compile(
            "\\[(?:\"[A-Z]{2}\"(?:,\"[A-Z]{2}\")*)?\\]");
    /** 金额配置允许的最大值，单位为 NGN，固定为 99999999999999999.99。 */
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");
    /** 严格解析和输出 HH:mm 的日内时间格式，不允许秒或纳秒。 */
    private static final DateTimeFormatter TIME_FORMATTER = new DateTimeFormatterBuilder()
            .appendPattern("HH:mm")
            .toFormatter(Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);

    /** 注册成功时一次性赠送的非负 NGN 金额配置，最多两位小数。 */
    public static final SettingKey<BigDecimal> REG_GIFT_AMOUNT = new SettingKey<>(
            "REG_GIFT_AMOUNT",
            SettingKeys::parseAmount,
            SettingKeys::formatAmount);
    /** 无需地区异常提示的两位国家或地区代码配置，规范值为大写、去重且排序的 JSON 数组。 */
    public static final SettingKey<List<String>> NORMAL_REGISTRATION_COUNTRY_CODES =
            new SettingKey<>(
                    "NORMAL_REGISTRATION_COUNTRY_CODES",
                    SettingKeys::parseCountryCodes,
                    SettingKeys::formatCountryCodes);
    /** 可选 Telegram 客服链接配置，清空时删除对应配置记录。 */
    public static final SettingKey<String> TELEGRAM_SUPPORT_LINK = new SettingKey<>(
            "TELEGRAM_SUPPORT_LINK", SettingKeys::parseText, SettingKeys::formatText);
    /** 可选 Telegram 频道链接配置，清空时删除对应配置记录。 */
    public static final SettingKey<String> TELEGRAM_CHANNEL_LINK = new SettingKey<>(
            "TELEGRAM_CHANNEL_LINK", SettingKeys::parseText, SettingKeys::formatText);
    /** 可选 Telegram 机器人链接配置，清空时删除对应配置记录。 */
    public static final SettingKey<String> TELEGRAM_BOT_LINK = new SettingKey<>(
            "TELEGRAM_BOT_LINK", SettingKeys::parseText, SettingKeys::formatText);
    /** 客服服务时间展示文案配置，不参与服务器时间规则判断。 */
    public static final SettingKey<String> SUPPORT_HOURS = new SettingKey<>(
            "SUPPORT_HOURS", SettingKeys::parseText, SettingKeys::formatText);

    /** 支付完成后允许跳转的来源列表配置，以逗号分隔规范来源。 */
    public static final SettingKey<List<URI>> PAYMENT_REDIRECT_ORIGINS = new SettingKey<>(
            "PAYMENT_REDIRECT_ORIGINS",
            SettingKeys::parseOrigins,
            SettingKeys::formatOrigins);

    /** L1 推荐层级奖励百分比配置，范围 0（含）至 100（不含），最多两位小数。 */
    public static final SettingKey<BigDecimal> REFERRAL_LEVEL_REWARD_L1_RATE = percentageKey(
            "REFERRAL_LEVEL_REWARD_L1_RATE");
    /** L2 推荐层级奖励百分比配置，范围 0（含）至 100（不含），最多两位小数。 */
    public static final SettingKey<BigDecimal> REFERRAL_LEVEL_REWARD_L2_RATE = percentageKey(
            "REFERRAL_LEVEL_REWARD_L2_RATE");
    /** L3 推荐层级奖励百分比配置，范围 0（含）至 100（不含），最多两位小数。 */
    public static final SettingKey<BigDecimal> REFERRAL_LEVEL_REWARD_L3_RATE = percentageKey(
            "REFERRAL_LEVEL_REWARD_L3_RATE");

    /** 提现申请金额的手续费百分比配置，范围 0（含）至 100（不含），最多两位小数。 */
    public static final SettingKey<BigDecimal> WITHDRAWAL_FEE_RATE = percentageKey(
            "WITHDRAWAL_FEE_RATE");
    /** 允许提现的最小正整数 NGN 金额配置。 */
    public static final SettingKey<BigDecimal> WITHDRAWAL_MIN_AMOUNT =
            positiveIntegerAmountKey("WITHDRAWAL_MIN_AMOUNT");
    /** 允许提现的最大正整数 NGN 金额配置，不得小于最小金额。 */
    public static final SettingKey<BigDecimal> WITHDRAWAL_MAX_AMOUNT =
            positiveIntegerAmountKey("WITHDRAWAL_MAX_AMOUNT");
    /** 是否启用提现申请时间限制的配置，关闭时忽略星期和时段限制。 */
    public static final SettingKey<Boolean> WITHDRAWAL_SUBMISSION_WINDOW_ENABLED = booleanKey(
            "WITHDRAWAL_SUBMISSION_WINDOW_ENABLED");
    /** 提现申请允许星期集合配置，启用时间限制时非空。 */
    public static final SettingKey<Set<DayOfWeek>> WITHDRAWAL_SUBMISSION_WEEKDAYS = weekdaysKey(
            "WITHDRAWAL_SUBMISSION_WEEKDAYS");
    /** 提现日内时段的本地开始时间配置，包含该时刻，格式 HH:mm。 */
    public static final SettingKey<LocalTime> WITHDRAWAL_SUBMISSION_START_TIME = timeKey(
            "WITHDRAWAL_SUBMISSION_START_TIME");
    /** 提现日内时段的本地结束时间配置，不包含该时刻，格式 HH:mm。 */
    public static final SettingKey<LocalTime> WITHDRAWAL_SUBMISSION_END_TIME = timeKey(
            "WITHDRAWAL_SUBMISSION_END_TIME");
    /** 提现申请时间限制使用的 IANA 时区配置，与工作时区独立。 */
    public static final SettingKey<ZoneId> WITHDRAWAL_SUBMISSION_TIME_ZONE = timeZoneKey(
            "WITHDRAWAL_SUBMISSION_TIME_ZONE");
    /** 允许领取产品工作收益的星期集合配置，空集合表示暂停工作。 */
    public static final SettingKey<Set<DayOfWeek>> WORK_SCHEDULE_WEEKDAYS = weekdaysKey(
            "WORK_SCHEDULE_WEEKDAYS");
    /** 确定工作日期及新产品订单到期时间的 IANA 时区配置。 */
    public static final SettingKey<ZoneId> WORK_SCHEDULE_TIME_ZONE = timeZoneKey(
            "WORK_SCHEDULE_TIME_ZONE");

    /** 按唯一配置名称索引的只读注册表，供管理和读取时验证支持范围。 */
    private static final Map<String, SettingKey<?>> KEYS_BY_NAME = Map.ofEntries(
            Map.entry(REG_GIFT_AMOUNT.getName(), REG_GIFT_AMOUNT),
            Map.entry(NORMAL_REGISTRATION_COUNTRY_CODES.getName(),
                    NORMAL_REGISTRATION_COUNTRY_CODES),
            Map.entry(TELEGRAM_SUPPORT_LINK.getName(), TELEGRAM_SUPPORT_LINK),
            Map.entry(TELEGRAM_CHANNEL_LINK.getName(), TELEGRAM_CHANNEL_LINK),
            Map.entry(TELEGRAM_BOT_LINK.getName(), TELEGRAM_BOT_LINK),
            Map.entry(SUPPORT_HOURS.getName(), SUPPORT_HOURS),
            Map.entry(PAYMENT_REDIRECT_ORIGINS.getName(), PAYMENT_REDIRECT_ORIGINS),
            Map.entry(REFERRAL_LEVEL_REWARD_L1_RATE.getName(), REFERRAL_LEVEL_REWARD_L1_RATE),
            Map.entry(REFERRAL_LEVEL_REWARD_L2_RATE.getName(), REFERRAL_LEVEL_REWARD_L2_RATE),
            Map.entry(REFERRAL_LEVEL_REWARD_L3_RATE.getName(), REFERRAL_LEVEL_REWARD_L3_RATE),
            Map.entry(WITHDRAWAL_FEE_RATE.getName(), WITHDRAWAL_FEE_RATE),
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
    /** 注册表中全部配置名称的只读快照，不承诺遍历顺序。 */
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
                || !DecimalUtils.hasAtMostDecimalPlaces(value)
                || value.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Invalid Setting amount");
        }
        return DecimalUtils.format(value);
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
        if (!(value != null && value.signum() > 0 && DecimalUtils.hasAtMostDecimalPlaces(value, 0))
                || value.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Invalid Setting amount");
        }
        return DecimalUtils.format(value, 0);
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
                || !DecimalUtils.hasAtMostDecimalPlaces(value)) {
            throw new IllegalArgumentException("Invalid Setting percentage");
        }
        return DecimalUtils.format(value);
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
