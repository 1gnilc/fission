package com.gnilc.fission.setting.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.admin.entity.bo.AdminBo;
import com.gnilc.fission.admin.service.AdminService;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.setting.SettingKey;
import com.gnilc.fission.setting.SettingKeyRegistry;
import com.gnilc.fission.setting.SettingKeys;
import com.gnilc.fission.setting.dao.SettingDao;
import com.gnilc.fission.setting.dao.SettingLogDao;
import com.gnilc.fission.setting.entity.bo.SettingBo;
import com.gnilc.fission.setting.entity.bo.SettingLogBo;
import com.gnilc.fission.setting.entity.dto.CustomerSupportSettingsDto;
import com.gnilc.fission.setting.entity.dto.PaymentSettingDto;
import com.gnilc.fission.setting.entity.dto.RegSettingDto;
import com.gnilc.fission.setting.entity.dto.ReferralLevelSettingDto;
import com.gnilc.fission.setting.entity.dto.SettingLogPageDto;
import com.gnilc.fission.setting.entity.dto.WithdrawalSettingDto;
import com.gnilc.fission.setting.entity.dto.WorkSettingDto;
import com.gnilc.fission.setting.entity.vo.CustomerSupportSettingsVo;
import com.gnilc.fission.setting.entity.vo.PaymentSettingVo;
import com.gnilc.fission.setting.entity.vo.RegSettingVo;
import com.gnilc.fission.setting.entity.vo.ReferralLevelSettingVo;
import com.gnilc.fission.setting.entity.vo.SettingLogVo;
import com.gnilc.fission.setting.entity.vo.WithdrawalSettingVo;
import com.gnilc.fission.setting.entity.vo.WorkSettingVo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 读取 typed Settings、管理 Reg Setting 并查询不可变 Setting Logs。 */
@Service
public class SettingService {
    private final SettingKeyRegistry keyRegistry;
    private final SettingDao settingDao;
    private final SettingLogDao settingLogDao;
    private final AdminService adminService;
    private final UserContextService userContextService;
    private final I18nMessageService i18nMessageService;

    /** 创建 Setting 应用服务。 */
    public SettingService(
            SettingKeyRegistry keyRegistry,
            SettingDao settingDao,
            SettingLogDao settingLogDao,
            AdminService adminService,
            UserContextService userContextService,
            I18nMessageService i18nMessageService) {
        this.keyRegistry = keyRegistry;
        this.settingDao = settingDao;
        this.settingLogDao = settingLogDao;
        this.adminService = adminService;
        this.userContextService = userContextService;
        this.i18nMessageService = i18nMessageService;
    }

    /** 读取并解析指定 typed Setting。 */
    public <T> T get(SettingKey<T> key) {
        return parseStoredValue(key, settingDao.selectById(key.getName()));
    }

    public SettingGroup readGroup(List<SettingKey<?>> keys, boolean sharedLock) {
        var query = new LambdaQueryWrapper<SettingBo>()
                .in(SettingBo::getName, keys.stream().map(SettingKey::getName).toList())
                .orderByAsc(SettingBo::getName)
                .last(sharedLock, "FOR SHARE");
        return new SettingGroup(settingDao.selectList(query));
    }

    public final class SettingGroup {
        private final Map<String, SettingBo> byName;

        private SettingGroup(List<SettingBo> rows) {
            byName = rows.stream().collect(Collectors.toMap(SettingBo::getName, Function.identity()));
        }

        public <T> T get(SettingKey<T> key) {
            return parseStoredValue(key, byName.get(key.getName()));
        }
    }

    /** 查询 Reg Setting。 */
    public RegSettingVo getRegSetting() {
        RegSettingVo result = new RegSettingVo();
        result.setRegGiftAmount(get(SettingKeys.REG_GIFT_AMOUNT));
        result.setNormalRegistrationCountryCodes(getNormalRegistrationCountryCodes());
        return result;
    }

    /** 读取无需注册地警告的国家/地区代码；尚未配置时返回空集合。 */
    public List<String> getNormalRegistrationCountryCodes() {
        SettingBo setting = settingDao.selectById(
                SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES.getName());
        if (setting == null) {
            return List.of();
        }
        try {
            List<String> values = SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES.parse(
                    setting.getValue());
            if (!SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES.format(values)
                    .equals(setting.getValue())) {
                throw new IllegalArgumentException(
                        "Non-canonical stored registration country codes");
            }
            return values;
        } catch (IllegalArgumentException exception) {
            throw new UnknownErrorException(
                    i18nMessageService.get("system.setting.value.invalid"), exception);
        }
    }

    /** 查询 Payment Setting；尚未配置 Redirect Origins 时返回空值。 */
    public PaymentSettingVo getPaymentSetting() {
        SettingBo setting = settingDao.selectById(
                SettingKeys.PAYMENT_REDIRECT_ORIGINS.getName());
        PaymentSettingVo result = new PaymentSettingVo();
        if (setting != null) {
            result.setRedirectOrigins(formatPaymentOrigins(setting.getValue()));
        }
        return result;
    }

    /** 一次性读取 L1-L3 Referral Level Reward rate。 */
    public ReferralLevelRates getReferralLevelRates() {
        List<SettingKey<BigDecimal>> keys = referralLevelKeys();
        Map<String, SettingBo> byName = settingDao.selectByIds(
                        keys.stream().map(SettingKey::getName).toList()).stream()
                .collect(Collectors.toMap(SettingBo::getName, Function.identity()));
        return new ReferralLevelRates(
                parseStoredValue(keys.get(0), byName.get(keys.get(0).getName())),
                parseStoredValue(keys.get(1), byName.get(keys.get(1).getName())),
                parseStoredValue(keys.get(2), byName.get(keys.get(2).getName())));
    }

    public ReferralLevelSettingVo getReferralLevelSetting() {
        ReferralLevelRates rates = getReferralLevelRates();
        ReferralLevelSettingVo result = new ReferralLevelSettingVo();
        result.setLevel1Rate(SettingKeys.REFERRAL_LEVEL_REWARD_L1_RATE.format(rates.getLevel1()));
        result.setLevel2Rate(SettingKeys.REFERRAL_LEVEL_REWARD_L2_RATE.format(rates.getLevel2()));
        result.setLevel3Rate(SettingKeys.REFERRAL_LEVEL_REWARD_L3_RATE.format(rates.getLevel3()));
        return result;
    }

    private List<SettingKey<?>> withdrawalKeys() {
        return List.of(
                SettingKeys.WITHDRAWAL_FEE_RATE,
                SettingKeys.WITHDRAWAL_MIN_AMOUNT,
                SettingKeys.WITHDRAWAL_MAX_AMOUNT,
                SettingKeys.WITHDRAWAL_SUBMISSION_WINDOW_ENABLED,
                SettingKeys.WITHDRAWAL_SUBMISSION_WEEKDAYS,
                SettingKeys.WITHDRAWAL_SUBMISSION_START_TIME,
                SettingKeys.WITHDRAWAL_SUBMISSION_END_TIME,
                SettingKeys.WITHDRAWAL_SUBMISSION_TIME_ZONE,
                SettingKeys.WITHDRAWAL_DAILY_LIMIT);
    }

    @Transactional(readOnly = true)
    public WithdrawalSettings getWithdrawalSettings() {
        // One statement preserves the setting group's snapshot inside READ_COMMITTED callers.
        Map<String, SettingBo> byName = settingDao.selectByIds(withdrawalKeys().stream()
                        .map(SettingKey::getName).toList()).stream()
                .collect(Collectors.toMap(SettingBo::getName, Function.identity()));
        try {
            return new WithdrawalSettings(
                    parseStoredValue(SettingKeys.WITHDRAWAL_FEE_RATE, byName.get(SettingKeys.WITHDRAWAL_FEE_RATE.getName())),
                    parseStoredValue(SettingKeys.WITHDRAWAL_MIN_AMOUNT, byName.get(SettingKeys.WITHDRAWAL_MIN_AMOUNT.getName())),
                    parseStoredValue(SettingKeys.WITHDRAWAL_MAX_AMOUNT, byName.get(SettingKeys.WITHDRAWAL_MAX_AMOUNT.getName())),
                    new WithdrawalSubmissionWindow(
                            parseStoredValue(SettingKeys.WITHDRAWAL_SUBMISSION_WINDOW_ENABLED, byName.get(SettingKeys.WITHDRAWAL_SUBMISSION_WINDOW_ENABLED.getName())),
                            parseStoredValue(SettingKeys.WITHDRAWAL_SUBMISSION_WEEKDAYS, byName.get(SettingKeys.WITHDRAWAL_SUBMISSION_WEEKDAYS.getName())),
                            parseStoredValue(SettingKeys.WITHDRAWAL_SUBMISSION_START_TIME, byName.get(SettingKeys.WITHDRAWAL_SUBMISSION_START_TIME.getName())),
                            parseStoredValue(SettingKeys.WITHDRAWAL_SUBMISSION_END_TIME, byName.get(SettingKeys.WITHDRAWAL_SUBMISSION_END_TIME.getName())),
                            parseStoredValue(SettingKeys.WITHDRAWAL_SUBMISSION_TIME_ZONE, byName.get(SettingKeys.WITHDRAWAL_SUBMISSION_TIME_ZONE.getName()))),
                    parseStoredValue(SettingKeys.WITHDRAWAL_DAILY_LIMIT, byName.get(SettingKeys.WITHDRAWAL_DAILY_LIMIT.getName())));
        } catch (IllegalArgumentException exception) {
            throw new UnknownErrorException(
                    i18nMessageService.get("system.setting.value.invalid"), exception);
        }
    }

    public WithdrawalSettingVo getWithdrawalSetting() {
        WithdrawalSettings values = getWithdrawalSettings();
        WithdrawalSettingVo result = new WithdrawalSettingVo();
        result.setDailyLimit(SettingKeys.WITHDRAWAL_DAILY_LIMIT.format(values.getDailyLimit()));
        result.setFeeRate(SettingKeys.WITHDRAWAL_FEE_RATE.format(values.getFeeRate()));
        result.setMinAmount(values.getMinAmount());
        result.setMaxAmount(values.getMaxAmount());
        WithdrawalSubmissionWindow window = values.getSubmissionWindow();
        result.setSubmissionWindowEnabled(window.isEnabled());
        result.setSubmissionWeekdays(window.getAllowedWeekdays());
        result.setSubmissionStart(SettingKeys.WITHDRAWAL_SUBMISSION_START_TIME.format(
                window.getStartTime()));
        result.setSubmissionEnd(SettingKeys.WITHDRAWAL_SUBMISSION_END_TIME.format(
                window.getEndTime()));
        result.setSubmissionTimeZone(SettingKeys.WITHDRAWAL_SUBMISSION_TIME_ZONE.format(
                window.getTimeZone()));
        return result;
    }

    @Transactional
    public void updateWithdrawalSetting(WithdrawalSettingDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.setting.withdrawal.required"));
        List<SettingKey<?>> keys = withdrawalKeys();
        List<String> values = List.of(
                canonicalValue(SettingKeys.WITHDRAWAL_FEE_RATE, dto.getFeeRate()),
                canonicalValue(SettingKeys.WITHDRAWAL_MIN_AMOUNT, dto.getMinAmount()),
                canonicalValue(SettingKeys.WITHDRAWAL_MAX_AMOUNT, dto.getMaxAmount()),
                canonicalFormattedValue(SettingKeys.WITHDRAWAL_SUBMISSION_WINDOW_ENABLED,
                        dto.getSubmissionWindowEnabled()),
                canonicalFormattedValue(SettingKeys.WITHDRAWAL_SUBMISSION_WEEKDAYS,
                        dto.getSubmissionWeekdays()),
                canonicalValue(SettingKeys.WITHDRAWAL_SUBMISSION_START_TIME,
                        dto.getSubmissionStart()),
                canonicalValue(SettingKeys.WITHDRAWAL_SUBMISSION_END_TIME,
                        dto.getSubmissionEnd()),
                canonicalValue(SettingKeys.WITHDRAWAL_SUBMISSION_TIME_ZONE,
                        dto.getSubmissionTimeZone()),
                canonicalValue(SettingKeys.WITHDRAWAL_DAILY_LIMIT, dto.getDailyLimit()));
        BigDecimal min = SettingKeys.WITHDRAWAL_MIN_AMOUNT.parse(values.get(1));
        BigDecimal max = SettingKeys.WITHDRAWAL_MAX_AMOUNT.parse(values.get(2));
        Preconditions.checkArgument(min.signum() > 0 && max.compareTo(min) >= 0,
                i18nMessageService.get("system.setting.withdrawal.range.invalid"));
        boolean windowEnabled = SettingKeys.WITHDRAWAL_SUBMISSION_WINDOW_ENABLED.parse(
                values.get(3));
        Set<DayOfWeek> weekdays = SettingKeys.WITHDRAWAL_SUBMISSION_WEEKDAYS.parse(values.get(4));
        LocalTime start = SettingKeys.WITHDRAWAL_SUBMISSION_START_TIME.parse(values.get(5));
        LocalTime end = SettingKeys.WITHDRAWAL_SUBMISSION_END_TIME.parse(values.get(6));
        ZoneId timeZone = SettingKeys.WITHDRAWAL_SUBMISSION_TIME_ZONE.parse(values.get(7));
        try {
            new WithdrawalSubmissionWindow(
                    windowEnabled, weekdays, start, end, timeZone);
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.setting.withdrawal.value.invalid"), exception);
        }
        updateSettings(keys, values);
    }

    /** 读取当前 Work Schedule。 */
    @Transactional(readOnly = true)
    public WorkSchedule getWorkSchedule() {
        return new WorkSchedule(
                get(SettingKeys.WORK_SCHEDULE_WEEKDAYS),
                get(SettingKeys.WORK_SCHEDULE_TIME_ZONE));
    }

    /** 查询 Work Setting。 */
    public WorkSettingVo getWorkSetting() {
        WorkSchedule schedule = getWorkSchedule();
        WorkSettingVo result = new WorkSettingVo();
        result.setAllowedWeekdays(schedule.getAllowedWeekdays());
        result.setTimeZone(SettingKeys.WORK_SCHEDULE_TIME_ZONE.format(
                schedule.getTimeZone()));
        return result;
    }

    /** 原子更新 Work Setting 并记录各项 Setting Log。 */
    @Transactional
    public void updateWorkSetting(WorkSettingDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.setting.work.required"));
        List<SettingKey<?>> keys = List.of(
                SettingKeys.WORK_SCHEDULE_WEEKDAYS,
                SettingKeys.WORK_SCHEDULE_TIME_ZONE);
        List<String> values = List.of(
                canonicalWorkFormattedValue(SettingKeys.WORK_SCHEDULE_WEEKDAYS,
                        dto.getAllowedWeekdays()),
                canonicalWorkValue(SettingKeys.WORK_SCHEDULE_TIME_ZONE,
                        dto.getTimeZone()));
        updateSettings(keys, values);
    }

    @Transactional
    public void updateReferralLevelSetting(ReferralLevelSettingDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.setting.referralLevel.required"));
        List<SettingKey<BigDecimal>> keys = referralLevelKeys();
        List<String> values = List.of(
                canonicalRate(keys.get(0), dto.getLevel1Rate()),
                canonicalRate(keys.get(1), dto.getLevel2Rate()),
                canonicalRate(keys.get(2), dto.getLevel3Rate()));
        List<SettingBo> changed = new ArrayList<>();
        List<String> oldValues = new ArrayList<>();
        for (int index = 0; index < keys.size(); index++) {
            SettingKey<BigDecimal> key = keys.get(index);
            SettingBo setting = settingDao.selectByNameForUpdate(key.getName());
            String oldValue = key.format(parseStoredValue(key, setting));
            if (!oldValue.equals(values.get(index))) {
                oldValues.add(oldValue);
                setting.setValue(values.get(index));
                changed.add(setting);
            }
        }
        if (changed.isEmpty()) {
            return;
        }
        AdminBo admin = adminService.getAdminByUserId(userContextService.getUserId());
        Preconditions.checkError(admin != null && admin.getId() != null,
                i18nMessageService.get("system.setting.admin.missing"));
        for (int index = 0; index < changed.size(); index++) {
            SettingBo setting = changed.get(index);
            Preconditions.checkError(settingDao.updateById(setting) == 1,
                    i18nMessageService.get("system.setting.update.failed"));
            appendSettingLog(setting.getName(), oldValues.get(index),
                    setting.getValue(), admin.getId());
        }
    }

    /** 更新 Reg Setting 并追加审计日志。 */
    @Transactional
    public void updateRegSetting(RegSettingDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.setting.reg.required"));
        String newAmount = canonicalizeRegGiftAmount(dto.getRegGiftAmount());
        String newCountryCodes = canonicalizeNormalRegistrationCountryCodes(
                dto.getNormalRegistrationCountryCodes());
        SettingBo amountSetting = settingDao.selectByNameForUpdate(
                SettingKeys.REG_GIFT_AMOUNT.getName());
        Preconditions.checkError(amountSetting != null,
                i18nMessageService.get("system.setting.value.missing"));
        String oldAmount = formatStoredValue(amountSetting);
        SettingBo countryCodesSetting = settingDao.selectByNameForUpdate(
                SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES.getName());
        String oldCountryCodes = countryCodesSetting == null
                ? "[]"
                : canonicalStoredValue(
                        SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES,
                        countryCodesSetting);
        boolean amountChanged = !oldAmount.equals(newAmount);
        boolean countryCodesChanged = !oldCountryCodes.equals(newCountryCodes);
        if (!amountChanged && !countryCodesChanged) {
            return;
        }

        AdminBo admin = adminService.getAdminByUserId(userContextService.getUserId());
        Preconditions.checkError(admin != null && admin.getId() != null,
                i18nMessageService.get("system.setting.admin.missing"));
        if (amountChanged) {
            amountSetting.setValue(newAmount);
            Preconditions.checkError(settingDao.updateById(amountSetting) == 1,
                    i18nMessageService.get("system.setting.update.failed"));
            appendSettingLog(
                    amountSetting.getName(), oldAmount, newAmount, admin.getId());
        }
        if (countryCodesChanged) {
            if (countryCodesSetting == null) {
                countryCodesSetting = new SettingBo();
                countryCodesSetting.setName(
                        SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES.getName());
                countryCodesSetting.setValue(newCountryCodes);
                Preconditions.checkError(settingDao.insert(countryCodesSetting) == 1,
                        i18nMessageService.get("system.setting.update.failed"));
            } else {
                countryCodesSetting.setValue(newCountryCodes);
                Preconditions.checkError(settingDao.updateById(countryCodesSetting) == 1,
                        i18nMessageService.get("system.setting.update.failed"));
            }
            appendSettingLog(
                    SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES.getName(),
                    oldCountryCodes,
                    newCountryCodes,
                    admin.getId());
        }
    }

    /** 创建或更新已注册的 Payment Redirect Origins。 */
    @Transactional
    public void updatePaymentSetting(PaymentSettingDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.setting.payment.required"));
        String newValue = formatPaymentOrigins(dto.getRedirectOrigins());
        SettingBo setting = settingDao.selectByNameForUpdate(
                SettingKeys.PAYMENT_REDIRECT_ORIGINS.getName());
        String oldValue = setting == null ? null : formatPaymentOrigins(setting.getValue());
        if (newValue.equals(oldValue)) {
            return;
        }

        AdminBo admin = adminService.getAdminByUserId(userContextService.getUserId());
        Preconditions.checkError(admin != null && admin.getId() != null,
                i18nMessageService.get("system.setting.admin.missing"));
        if (setting == null) {
            setting = new SettingBo();
            setting.setName(SettingKeys.PAYMENT_REDIRECT_ORIGINS.getName());
            setting.setValue(newValue);
            Preconditions.checkError(settingDao.insert(setting) == 1,
                    i18nMessageService.get("system.setting.update.failed"));
        } else {
            setting.setValue(newValue);
            Preconditions.checkError(settingDao.updateById(setting) == 1,
                    i18nMessageService.get("system.setting.update.failed"));
        }

        SettingLogBo log = new SettingLogBo();
        log.setName(setting.getName());
        log.setOldValue(oldValue);
        log.setNewValue(newValue);
        log.setAdminId(admin.getId());
        Preconditions.checkError(settingLogDao.insert(log) == 1,
                i18nMessageService.get("system.setting.update.failed"));
    }

    /** Query the fixed Customer Support Settings group. */
    public CustomerSupportSettingsVo getCustomerSupportSettings() {
        CustomerSupportSettingsVo result = new CustomerSupportSettingsVo();
        result.setTelegramSupportLink(getOptional(SettingKeys.TELEGRAM_SUPPORT_LINK));
        result.setTelegramChannelLink(getOptional(SettingKeys.TELEGRAM_CHANNEL_LINK));
        result.setTelegramBotLink(getOptional(SettingKeys.TELEGRAM_BOT_LINK));
        result.setSupportHours(get(SettingKeys.SUPPORT_HOURS));
        result.setThirdPartySupportScriptUrl(getOptional(
                SettingKeys.THIRD_PARTY_SUPPORT_SCRIPT_URL));
        return result;
    }

    /** Atomically replace Customer Support Settings and audit each changed value. */
    @Transactional
    public void updateCustomerSupportSettings(CustomerSupportSettingsDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.setting.customerSupport.required"));
        validateTelegramLink(dto.getTelegramSupportLink());
        validateTelegramLink(dto.getTelegramChannelLink());
        validateTelegramLink(dto.getTelegramBotLink());
        validateSupportHours(dto.getSupportHours());
        validateThirdPartySupportScriptUrl(dto.getThirdPartySupportScriptUrl());

        SettingBo supportHours = settingDao.selectByNameForUpdate(
                SettingKeys.SUPPORT_HOURS.getName());
        Preconditions.checkError(supportHours != null,
                i18nMessageService.get("system.setting.value.missing"));
        SettingBo supportLink = settingDao.selectByNameForUpdate(
                SettingKeys.TELEGRAM_SUPPORT_LINK.getName());
        SettingBo channelLink = settingDao.selectByNameForUpdate(
                SettingKeys.TELEGRAM_CHANNEL_LINK.getName());
        SettingBo botLink = settingDao.selectByNameForUpdate(
                SettingKeys.TELEGRAM_BOT_LINK.getName());
        SettingBo thirdPartyScript = settingDao.selectByNameForUpdate(
                SettingKeys.THIRD_PARTY_SUPPORT_SCRIPT_URL.getName());
        if (Objects.equals(valueOf(supportLink), dto.getTelegramSupportLink())
                && Objects.equals(valueOf(channelLink), dto.getTelegramChannelLink())
                && Objects.equals(valueOf(botLink), dto.getTelegramBotLink())
                && Objects.equals(valueOf(thirdPartyScript),
                        dto.getThirdPartySupportScriptUrl())
                && Objects.equals(supportHours.getValue(), dto.getSupportHours())) {
            return;
        }

        AdminBo admin = adminService.getAdminByUserId(userContextService.getUserId());
        Preconditions.checkError(admin != null && admin.getId() != null,
                i18nMessageService.get("system.setting.admin.missing"));
        replaceSetting(
                SettingKeys.TELEGRAM_SUPPORT_LINK,
                supportLink,
                dto.getTelegramSupportLink(),
                admin.getId());
        replaceSetting(
                SettingKeys.TELEGRAM_CHANNEL_LINK,
                channelLink,
                dto.getTelegramChannelLink(),
                admin.getId());
        replaceSetting(
                SettingKeys.TELEGRAM_BOT_LINK,
                botLink,
                dto.getTelegramBotLink(),
                admin.getId());
        replaceSetting(
                SettingKeys.THIRD_PARTY_SUPPORT_SCRIPT_URL,
                thirdPartyScript,
                dto.getThirdPartySupportScriptUrl(),
                admin.getId());
        replaceSetting(
                SettingKeys.SUPPORT_HOURS,
                supportHours,
                dto.getSupportHours(),
                admin.getId());
    }

    /** 分页查询不可变 Setting Logs。 */
    public PageResult<SettingLogVo> getSettingLogPage(SettingLogPageDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.setting.log.query.required"));
        String name = dto.getName();
        if (name != null) {
            Preconditions.checkArgument(keyRegistry.supportsLogName(name),
                    i18nMessageService.get("system.setting.name.unsupported"));
        }
        Preconditions.checkArgument(dto.getAdminId() == null || dto.getAdminId() > 0,
                i18nMessageService.get("system.setting.log.admin.invalid"));
        Preconditions.checkArgument(dto.getCreateTimeFrom() == null
                        || dto.getCreateTimeTo() == null
                        || !dto.getCreateTimeFrom().isAfter(dto.getCreateTimeTo()),
                i18nMessageService.get("system.setting.log.range.invalid"));

        LambdaQueryWrapper<SettingLogBo> query = new LambdaQueryWrapper<SettingLogBo>()
                .eq(name != null, SettingLogBo::getName, name)
                .eq(dto.getAdminId() != null, SettingLogBo::getAdminId, dto.getAdminId())
                .ge(dto.getCreateTimeFrom() != null,
                        SettingLogBo::getCreateTime, dto.getCreateTimeFrom())
                .le(dto.getCreateTimeTo() != null,
                        SettingLogBo::getCreateTime, dto.getCreateTimeTo())
                .orderByDesc(SettingLogBo::getCreateTime)
                .orderByDesc(SettingLogBo::getId);
        IPage<SettingLogBo> page = settingLogDao.selectPage(dto.getPage(), query);
        List<SettingLogVo> logs = page.getRecords().stream().map(this::toVo).toList();
        return PageResult.of(page, logs);
    }

    /** 校验 Reg Gift Amount 输入并返回规范持久化值。 */
    private String canonicalizeRegGiftAmount(String amount) {
        try {
            return SettingKeys.REG_GIFT_AMOUNT.format(
                    SettingKeys.REG_GIFT_AMOUNT.parse(amount));
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.setting.amount.invalid"), exception);
        }
    }

    private String canonicalizeNormalRegistrationCountryCodes(List<String> countryCodes) {
        try {
            return SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES.format(countryCodes);
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get(
                            "system.setting.reg.normalRegistrationCountryCodes.invalid"),
                    exception);
        }
    }

    /** 校验已持久化 Reg Gift Amount 的规范格式。 */
    private String formatStoredValue(SettingBo setting) {
        try {
            String formatted = SettingKeys.REG_GIFT_AMOUNT.format(
                    SettingKeys.REG_GIFT_AMOUNT.parse(setting.getValue()));
            if (!formatted.equals(setting.getValue())) {
                throw new IllegalArgumentException("Non-canonical stored Setting amount");
            }
            return setting.getValue();
        } catch (IllegalArgumentException exception) {
            throw new UnknownErrorException(
                    i18nMessageService.get("system.setting.value.invalid"), exception);
        }
    }

    private String formatPaymentOrigins(String value) {
        try {
            return SettingKeys.PAYMENT_REDIRECT_ORIGINS.format(
                    SettingKeys.PAYMENT_REDIRECT_ORIGINS.parse(value));
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.setting.payment.origins.invalid"), exception);
        }
    }

    private List<SettingKey<BigDecimal>> referralLevelKeys() {
        return List.of(
                SettingKeys.REFERRAL_LEVEL_REWARD_L1_RATE,
                SettingKeys.REFERRAL_LEVEL_REWARD_L2_RATE,
                SettingKeys.REFERRAL_LEVEL_REWARD_L3_RATE);
    }

    private <T> T parseStoredValue(
            SettingKey<T> key,
            SettingBo setting) {
        Preconditions.checkError(setting != null,
                i18nMessageService.get("system.setting.value.missing"));
        try {
            T value = key.parse(setting.getValue());
            if (!key.format(value).equals(setting.getValue())) {
                throw new IllegalArgumentException("Non-canonical stored Setting value");
            }
            return value;
        } catch (IllegalArgumentException exception) {
            throw new UnknownErrorException(
                    i18nMessageService.get("system.setting.value.invalid"), exception);
        }
    }

    private String getOptional(SettingKey<String> key) {
        SettingBo setting = settingDao.selectById(key.getName());
        if (setting == null) {
            return null;
        }
        try {
            String value = key.parse(setting.getValue());
            if (!key.format(value).equals(setting.getValue())) {
                throw new IllegalArgumentException("Non-canonical stored Setting value");
            }
            return value;
        } catch (IllegalArgumentException exception) {
            throw new UnknownErrorException(
                    i18nMessageService.get("system.setting.value.invalid"), exception);
        }
    }

    private String canonicalRate(SettingKey<BigDecimal> key, String value) {
        try {
            return key.format(key.parse(value));
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.setting.percentage.invalid"), exception);
        }
    }

    private <T> String canonicalValue(SettingKey<T> key, String value) {
        try {
            return key.format(key.parse(value));
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.setting.withdrawal.value.invalid"), exception);
        }
    }

    private <T> String canonicalFormattedValue(SettingKey<T> key, T value) {
        try {
            return key.format(value);
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.setting.withdrawal.value.invalid"), exception);
        }
    }

    private <T> String canonicalWorkValue(SettingKey<T> key, String value) {
        try {
            return key.format(key.parse(value));
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.setting.work.value.invalid"), exception);
        }
    }

    private <T> String canonicalWorkFormattedValue(SettingKey<T> key, T value) {
        try {
            return key.format(value);
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.setting.work.value.invalid"), exception);
        }
    }

    @Transactional
    public void update(SettingKey<?> key, String canonicalValue) {
        updateGroup(List.of(key), List.of(canonicalValue));
    }

    @Transactional
    public void updateGroup(List<SettingKey<?>> keys, List<String> values) {
        Preconditions.checkArgument(keys.size() == values.size(),
                i18nMessageService.get("system.setting.value.invalid"));
        for (int i = 0; i < keys.size(); i++) {
            Preconditions.checkArgument(canonicalStoredInput(keys.get(i), values.get(i)),
                    i18nMessageService.get("system.setting.value.invalid"));
        }
        updateSettings(keys, values);
    }

    private boolean canonicalStoredInput(SettingKey<?> key, String value) {
        try { return value != null && value.equals(formatUnknownKey(key, value)); }
        catch (IllegalArgumentException exception) { return false; }
    }
    private void updateSettings(List<SettingKey<?>> keys, List<String> values) {
        List<SettingBo> changed = new ArrayList<>();
        List<String> oldValues = new ArrayList<>();
        for (int index = 0; index < keys.size(); index++) {
            SettingKey<?> key = keys.get(index);
            SettingBo setting = settingDao.selectByNameForUpdate(key.getName());
            Preconditions.checkError(setting != null,
                    i18nMessageService.get("system.setting.value.missing"));
            String oldValue = canonicalStoredValue(key, setting);
            if (!oldValue.equals(values.get(index))) {
                oldValues.add(oldValue);
                setting.setValue(values.get(index));
                changed.add(setting);
            }
        }
        if (changed.isEmpty()) {
            return;
        }
        AdminBo admin = adminService.getAdminByUserId(userContextService.getUserId());
        Preconditions.checkError(admin != null && admin.getId() != null,
                i18nMessageService.get("system.setting.admin.missing"));
        for (int index = 0; index < changed.size(); index++) {
            SettingBo setting = changed.get(index);
            Preconditions.checkError(settingDao.updateById(setting) == 1,
                    i18nMessageService.get("system.setting.update.failed"));
            appendSettingLog(setting.getName(), oldValues.get(index),
                    setting.getValue(), admin.getId());
        }
    }

    private String canonicalStoredValue(SettingKey<?> key, SettingBo setting) {
        try {
            return formatUnknownKey(key, setting.getValue());
        } catch (IllegalArgumentException exception) {
            throw new UnknownErrorException(
                    i18nMessageService.get("system.setting.value.invalid"), exception);
        }
    }

    @SuppressWarnings("unchecked")
    private <T> String formatUnknownKey(SettingKey<?> key, String value) {
        SettingKey<T> typedKey = (SettingKey<T>) key;
        String formatted = typedKey.format(typedKey.parse(value));
        if (!formatted.equals(value)) {
            throw new IllegalArgumentException("Non-canonical stored Setting value");
        }
        return formatted;
    }

    private void appendSettingLog(
            String name,
            String oldValue,
            String newValue,
            Long adminId) {
        SettingLogBo log = new SettingLogBo();
        log.setName(name);
        log.setOldValue(oldValue);
        log.setNewValue(newValue);
        log.setAdminId(adminId);
        Preconditions.checkError(settingLogDao.insert(log) == 1,
                i18nMessageService.get("system.setting.update.failed"));
    }

    private void replaceSetting(
            SettingKey<String> key,
            SettingBo current,
            String newValue,
            Long adminId) {
        String oldValue = valueOf(current);
        if (Objects.equals(oldValue, newValue)) {
            return;
        }
        if (newValue == null) {
            Preconditions.checkError(current != null
                            && settingDao.deleteById(current.getName()) == 1,
                    i18nMessageService.get("system.setting.update.failed"));
        } else if (current == null) {
            SettingBo created = new SettingBo();
            created.setName(key.getName());
            created.setValue(key.format(newValue));
            Preconditions.checkError(settingDao.insert(created) == 1,
                    i18nMessageService.get("system.setting.update.failed"));
        } else {
            current.setValue(key.format(newValue));
            Preconditions.checkError(settingDao.updateById(current) == 1,
                    i18nMessageService.get("system.setting.update.failed"));
        }

        SettingLogBo log = new SettingLogBo();
        log.setName(key.getName());
        log.setOldValue(oldValue);
        log.setNewValue(newValue);
        log.setAdminId(adminId);
        Preconditions.checkError(settingLogDao.insert(log) == 1,
                i18nMessageService.get("system.setting.update.failed"));
    }

    private void validateTelegramLink(String value) {
        if (value == null) {
            return;
        }
        Preconditions.checkArgument(value.codePointCount(0, value.length()) <= 4000,
                i18nMessageService.get("system.setting.telegram.invalid"));
        try {
            URI uri = new URI(value);
            Preconditions.checkArgument(
                    "https".equalsIgnoreCase(uri.getScheme())
                            && "t.me".equalsIgnoreCase(uri.getHost())
                            && uri.getUserInfo() == null
                            && uri.getPort() == -1
                            && uri.getRawPath() != null
                            && !uri.getRawPath().isBlank()
                            && !"/".equals(uri.getRawPath()),
                    i18nMessageService.get("system.setting.telegram.invalid"));
        } catch (URISyntaxException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.setting.telegram.invalid"), exception);
        }
    }

    private void validateSupportHours(String value) {
        Preconditions.checkArgument(value != null
                        && !value.isBlank()
                        && value.codePointCount(0, value.length()) <= 4000,
                i18nMessageService.get("system.setting.supportHours.invalid"));
    }

    private void validateThirdPartySupportScriptUrl(String value) {
        if (value == null) {
            return;
        }
        Preconditions.checkArgument(value.codePointCount(0, value.length()) <= 4000,
                i18nMessageService.get("system.setting.thirdPartySupport.invalid"));
        try {
            URI uri = new URI(value);
            Preconditions.checkArgument(
                    uri.getScheme() != null
                            && Set.of("http", "https").contains(
                            uri.getScheme().toLowerCase(Locale.ROOT))
                            && uri.getHost() != null
                            && uri.getUserInfo() == null,
                    i18nMessageService.get("system.setting.thirdPartySupport.invalid"));
        } catch (URISyntaxException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.setting.thirdPartySupport.invalid"),
                    exception);
        }
    }

    private String valueOf(SettingBo setting) {
        return setting == null ? null : setting.getValue();
    }

    /** 将 Setting Log 持久化记录转换为输出。 */
    private SettingLogVo toVo(SettingLogBo log) {
        SettingLogVo result = new SettingLogVo();
        result.setId(log.getId());
        result.setCreateTime(log.getCreateTime());
        result.setName(log.getName());
        result.setOldValue(log.getOldValue());
        result.setNewValue(log.getNewValue());
        result.setAdminId(log.getAdminId());
        return result;
    }
}
