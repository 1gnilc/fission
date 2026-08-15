package com.gnilc.novum.setting.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.admin.entity.bo.AdminBo;
import com.gnilc.novum.admin.service.AdminService;
import com.gnilc.novum.context.UserContextService;
import com.gnilc.novum.setting.SettingKey;
import com.gnilc.novum.setting.SettingKeys;
import com.gnilc.novum.setting.dao.SettingDao;
import com.gnilc.novum.setting.dao.SettingLogDao;
import com.gnilc.novum.setting.entity.bo.SettingBo;
import com.gnilc.novum.setting.entity.bo.SettingLogBo;
import com.gnilc.novum.setting.entity.dto.CustomerSupportSettingsDto;
import com.gnilc.novum.setting.entity.dto.PaymentSettingDto;
import com.gnilc.novum.setting.entity.dto.RegSettingDto;
import com.gnilc.novum.setting.entity.dto.ReferralLevelSettingDto;
import com.gnilc.novum.setting.entity.dto.SettingLogPageDto;
import com.gnilc.novum.setting.entity.dto.WithdrawalSettingDto;
import com.gnilc.novum.setting.entity.vo.CustomerSupportSettingsVo;
import com.gnilc.novum.setting.entity.vo.PaymentSettingVo;
import com.gnilc.novum.setting.entity.vo.RegSettingVo;
import com.gnilc.novum.setting.entity.vo.ReferralLevelSettingVo;
import com.gnilc.novum.setting.entity.vo.SettingLogVo;
import com.gnilc.novum.setting.entity.vo.WithdrawalSettingVo;
import com.gnilc.novum.withdrawal.dao.WithdrawalAmountOptionDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalAmountOptionBo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 读取 typed Settings、管理 Reg Setting 并查询不可变 Setting Logs。 */
@Service
public class SettingService {
    private final SettingDao settingDao;
    private final SettingLogDao settingLogDao;
    private final AdminService adminService;
    private final UserContextService userContextService;
    private final WithdrawalAmountOptionDao withdrawalAmountOptionDao;
    private final I18nMessageService messages;

    /** 创建 Setting 应用服务。 */
    public SettingService(
            SettingDao settingDao,
            SettingLogDao settingLogDao,
            AdminService adminService,
            UserContextService userContextService,
            WithdrawalAmountOptionDao withdrawalAmountOptionDao,
            I18nMessageService messages) {
        this.settingDao = settingDao;
        this.settingLogDao = settingLogDao;
        this.adminService = adminService;
        this.userContextService = userContextService;
        this.withdrawalAmountOptionDao = withdrawalAmountOptionDao;
        this.messages = messages;
    }

    /** 读取并解析指定 typed Setting。 */
    public <T> T get(SettingKey<T> key) {
        SettingBo setting = settingDao.selectById(key.getName());
        Preconditions.checkError(setting != null,
                messages.get("system.setting.value.missing"));
        try {
            T value = key.parse(setting.getValue());
            if (!key.format(value).equals(setting.getValue())) {
                throw new IllegalArgumentException("Non-canonical stored Setting value");
            }
            return value;
        } catch (IllegalArgumentException exception) {
            throw new UnknownErrorException(
                    messages.get("system.setting.value.invalid"), exception);
        }
    }

    /** 查询 Reg Setting。 */
    public RegSettingVo getRegSetting() {
        RegSettingVo result = new RegSettingVo();
        result.setRegGiftAmount(
                SettingKeys.REG_GIFT_AMOUNT.format(
                        get(SettingKeys.REG_GIFT_AMOUNT)));
        return result;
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
                parseStoredRate(keys.get(0), byName.get(keys.get(0).getName())),
                parseStoredRate(keys.get(1), byName.get(keys.get(1).getName())),
                parseStoredRate(keys.get(2), byName.get(keys.get(2).getName())));
    }

    public ReferralLevelSettingVo getReferralLevelSetting() {
        ReferralLevelRates rates = getReferralLevelRates();
        ReferralLevelSettingVo result = new ReferralLevelSettingVo();
        result.setLevel1Rate(SettingKeys.REFERRAL_LEVEL_REWARD_L1_RATE.format(rates.level1()));
        result.setLevel2Rate(SettingKeys.REFERRAL_LEVEL_REWARD_L2_RATE.format(rates.level2()));
        result.setLevel3Rate(SettingKeys.REFERRAL_LEVEL_REWARD_L3_RATE.format(rates.level3()));
        return result;
    }

    @Transactional(readOnly = true)
    public WithdrawalSettings getWithdrawalSettings() {
        return new WithdrawalSettings(
                get(SettingKeys.WITHDRAWAL_FEE_RATE),
                get(SettingKeys.WITHDRAWAL_MIN_AMOUNT),
                get(SettingKeys.WITHDRAWAL_MAX_AMOUNT),
                get(SettingKeys.WITHDRAWAL_PROCESSING_START_TIME),
                get(SettingKeys.WITHDRAWAL_PROCESSING_END_TIME));
    }

    public WithdrawalSettingVo getWithdrawalSetting() {
        WithdrawalSettings values = getWithdrawalSettings();
        WithdrawalSettingVo result = new WithdrawalSettingVo();
        result.setFeeRate(SettingKeys.WITHDRAWAL_FEE_RATE.format(values.feeRate()));
        result.setMinAmount(SettingKeys.WITHDRAWAL_MIN_AMOUNT.format(values.minAmount()));
        result.setMaxAmount(SettingKeys.WITHDRAWAL_MAX_AMOUNT.format(values.maxAmount()));
        result.setProcessingStart(SettingKeys.WITHDRAWAL_PROCESSING_START_TIME.format(
                values.processingStart()));
        result.setProcessingEnd(SettingKeys.WITHDRAWAL_PROCESSING_END_TIME.format(
                values.processingEnd()));
        return result;
    }

    @Transactional
    public void updateWithdrawalSetting(WithdrawalSettingDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.setting.withdrawal.required"));
        List<SettingKey<?>> keys = List.of(
                SettingKeys.WITHDRAWAL_FEE_RATE,
                SettingKeys.WITHDRAWAL_MIN_AMOUNT,
                SettingKeys.WITHDRAWAL_MAX_AMOUNT,
                SettingKeys.WITHDRAWAL_PROCESSING_START_TIME,
                SettingKeys.WITHDRAWAL_PROCESSING_END_TIME);
        List<String> values = List.of(
                canonicalValue(SettingKeys.WITHDRAWAL_FEE_RATE, dto.getFeeRate()),
                canonicalValue(SettingKeys.WITHDRAWAL_MIN_AMOUNT, dto.getMinAmount()),
                canonicalValue(SettingKeys.WITHDRAWAL_MAX_AMOUNT, dto.getMaxAmount()),
                canonicalValue(SettingKeys.WITHDRAWAL_PROCESSING_START_TIME,
                        dto.getProcessingStart()),
                canonicalValue(SettingKeys.WITHDRAWAL_PROCESSING_END_TIME,
                        dto.getProcessingEnd()));
        BigDecimal min = SettingKeys.WITHDRAWAL_MIN_AMOUNT.parse(values.get(1));
        BigDecimal max = SettingKeys.WITHDRAWAL_MAX_AMOUNT.parse(values.get(2));
        Preconditions.checkArgument(min.signum() > 0 && max.compareTo(min) >= 0,
                messages.get("system.setting.withdrawal.range.invalid"));
        List<WithdrawalAmountOptionBo> options = withdrawalAmountOptionDao.selectList(
                Wrappers.<WithdrawalAmountOptionBo>lambdaQuery());
        Preconditions.checkArgument(options.stream().allMatch(option ->
                        option.getAmount().compareTo(min) >= 0
                                && option.getAmount().compareTo(max) <= 0),
                messages.get("system.setting.withdrawal.options.outsideRange"));

        List<SettingBo> changed = new ArrayList<>();
        List<String> oldValues = new ArrayList<>();
        for (int index = 0; index < keys.size(); index++) {
            SettingKey<?> key = keys.get(index);
            SettingBo setting = settingDao.selectByNameForUpdate(key.getName());
            Preconditions.checkError(setting != null,
                    messages.get("system.setting.value.missing"));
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
                messages.get("system.setting.admin.missing"));
        for (int index = 0; index < changed.size(); index++) {
            SettingBo setting = changed.get(index);
            Preconditions.checkError(settingDao.updateById(setting) == 1,
                    messages.get("system.setting.update.failed"));
            appendSettingLog(setting.getName(), oldValues.get(index),
                    setting.getValue(), admin.getId());
        }
    }

    @Transactional
    public void updateReferralLevelSetting(ReferralLevelSettingDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.setting.referralLevel.required"));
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
            String oldValue = key.format(parseStoredRate(key, setting));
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
                messages.get("system.setting.admin.missing"));
        for (int index = 0; index < changed.size(); index++) {
            SettingBo setting = changed.get(index);
            Preconditions.checkError(settingDao.updateById(setting) == 1,
                    messages.get("system.setting.update.failed"));
            appendSettingLog(setting.getName(), oldValues.get(index),
                    setting.getValue(), admin.getId());
        }
    }

    /** 更新 Reg Setting 并追加审计日志。 */
    @Transactional
    public void updateRegSetting(RegSettingDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.setting.reg.required"));
        String newValue = validateRegGiftAmount(dto.getRegGiftAmount());
        SettingBo setting = settingDao.selectByNameForUpdate(
                SettingKeys.REG_GIFT_AMOUNT.getName());
        Preconditions.checkError(setting != null,
                messages.get("system.setting.value.missing"));
        String oldValue = formatStoredValue(setting);
        if (oldValue.equals(newValue)) {
            return;
        }

        AdminBo admin = adminService.getAdminByUserId(userContextService.getUserId());
        Preconditions.checkError(admin != null && admin.getId() != null,
                messages.get("system.setting.admin.missing"));
        setting.setValue(newValue);
        Preconditions.checkError(settingDao.updateById(setting) == 1,
                messages.get("system.setting.update.failed"));

        SettingLogBo log = new SettingLogBo();
        log.setName(setting.getName());
        log.setOldValue(oldValue);
        log.setNewValue(newValue);
        log.setAdminId(admin.getId());
        Preconditions.checkError(settingLogDao.insert(log) == 1,
                messages.get("system.setting.update.failed"));
    }

    /** 创建或更新已注册的 Payment Redirect Origins。 */
    @Transactional
    public void updatePaymentSetting(PaymentSettingDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.setting.payment.required"));
        String newValue = formatPaymentOrigins(dto.getRedirectOrigins());
        SettingBo setting = settingDao.selectByNameForUpdate(
                SettingKeys.PAYMENT_REDIRECT_ORIGINS.getName());
        String oldValue = setting == null ? null : formatPaymentOrigins(setting.getValue());
        if (newValue.equals(oldValue)) {
            return;
        }

        AdminBo admin = adminService.getAdminByUserId(userContextService.getUserId());
        Preconditions.checkError(admin != null && admin.getId() != null,
                messages.get("system.setting.admin.missing"));
        if (setting == null) {
            setting = new SettingBo();
            setting.setName(SettingKeys.PAYMENT_REDIRECT_ORIGINS.getName());
            setting.setValue(newValue);
            Preconditions.checkError(settingDao.insert(setting) == 1,
                    messages.get("system.setting.update.failed"));
        } else {
            setting.setValue(newValue);
            Preconditions.checkError(settingDao.updateById(setting) == 1,
                    messages.get("system.setting.update.failed"));
        }

        SettingLogBo log = new SettingLogBo();
        log.setName(setting.getName());
        log.setOldValue(oldValue);
        log.setNewValue(newValue);
        log.setAdminId(admin.getId());
        Preconditions.checkError(settingLogDao.insert(log) == 1,
                messages.get("system.setting.update.failed"));
    }

    /** Query the fixed Customer Support Settings group. */
    public CustomerSupportSettingsVo getCustomerSupportSettings() {
        CustomerSupportSettingsVo result = new CustomerSupportSettingsVo();
        result.setTelegramSupportLink(getOptional(SettingKeys.TELEGRAM_SUPPORT_LINK));
        result.setTelegramChannelLink(getOptional(SettingKeys.TELEGRAM_CHANNEL_LINK));
        result.setSupportHours(get(SettingKeys.SUPPORT_HOURS));
        return result;
    }

    /** Atomically replace Customer Support Settings and audit each changed value. */
    @Transactional
    public void updateCustomerSupportSettings(CustomerSupportSettingsDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.setting.customerSupport.required"));
        validateTelegramLink(dto.getTelegramSupportLink());
        validateTelegramLink(dto.getTelegramChannelLink());
        validateSupportHours(dto.getSupportHours());

        SettingBo supportHours = settingDao.selectByNameForUpdate(
                SettingKeys.SUPPORT_HOURS.getName());
        Preconditions.checkError(supportHours != null,
                messages.get("system.setting.value.missing"));
        SettingBo supportLink = settingDao.selectByNameForUpdate(
                SettingKeys.TELEGRAM_SUPPORT_LINK.getName());
        SettingBo channelLink = settingDao.selectByNameForUpdate(
                SettingKeys.TELEGRAM_CHANNEL_LINK.getName());
        if (Objects.equals(valueOf(supportLink), dto.getTelegramSupportLink())
                && Objects.equals(valueOf(channelLink), dto.getTelegramChannelLink())
                && Objects.equals(supportHours.getValue(), dto.getSupportHours())) {
            return;
        }

        AdminBo admin = adminService.getAdminByUserId(userContextService.getUserId());
        Preconditions.checkError(admin != null && admin.getId() != null,
                messages.get("system.setting.admin.missing"));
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
                SettingKeys.SUPPORT_HOURS,
                supportHours,
                dto.getSupportHours(),
                admin.getId());
    }

    /** 分页查询不可变 Setting Logs。 */
    public PageResult<SettingLogVo> getSettingLogPage(SettingLogPageDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.setting.log.query.required"));
        String name = dto.getName();
        if (name != null) {
            Preconditions.checkArgument(SettingKeys.find(name).isPresent(),
                    messages.get("system.setting.name.unsupported"));
        }
        Preconditions.checkArgument(dto.getAdminId() == null || dto.getAdminId() > 0,
                messages.get("system.setting.log.admin.invalid"));
        Preconditions.checkArgument(dto.getCreateTimeFrom() == null
                        || dto.getCreateTimeTo() == null
                        || dto.getCreateTimeFrom().isBefore(dto.getCreateTimeTo()),
                messages.get("system.setting.log.range.invalid"));

        LambdaQueryWrapper<SettingLogBo> query = new LambdaQueryWrapper<SettingLogBo>()
                .eq(name != null, SettingLogBo::getName, name)
                .eq(dto.getAdminId() != null, SettingLogBo::getAdminId, dto.getAdminId())
                .ge(dto.getCreateTimeFrom() != null,
                        SettingLogBo::getCreateTime, dto.getCreateTimeFrom())
                .lt(dto.getCreateTimeTo() != null,
                        SettingLogBo::getCreateTime, dto.getCreateTimeTo())
                .orderByDesc(SettingLogBo::getCreateTime)
                .orderByDesc(SettingLogBo::getId);
        IPage<SettingLogBo> page = settingLogDao.selectPage(dto.getPage(), query);
        List<SettingLogVo> logs = page.getRecords().stream().map(this::toVo).toList();
        return PageResult.of(page, logs);
    }

    /** 校验 Reg Gift Amount 原值是否符合规范格式。 */
    private String validateRegGiftAmount(String amount) {
        try {
            String formatted = SettingKeys.REG_GIFT_AMOUNT.format(
                    SettingKeys.REG_GIFT_AMOUNT.parse(amount));
            if (!formatted.equals(amount)) {
                throw new IllegalArgumentException("Non-canonical Setting amount");
            }
            return amount;
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    messages.get("system.setting.amount.invalid"), exception);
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
                    messages.get("system.setting.value.invalid"), exception);
        }
    }

    private String formatPaymentOrigins(String value) {
        try {
            return SettingKeys.PAYMENT_REDIRECT_ORIGINS.format(
                    SettingKeys.PAYMENT_REDIRECT_ORIGINS.parse(value));
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    messages.get("system.setting.payment.origins.invalid"), exception);
        }
    }

    private List<SettingKey<BigDecimal>> referralLevelKeys() {
        return List.of(
                SettingKeys.REFERRAL_LEVEL_REWARD_L1_RATE,
                SettingKeys.REFERRAL_LEVEL_REWARD_L2_RATE,
                SettingKeys.REFERRAL_LEVEL_REWARD_L3_RATE);
    }

    private BigDecimal parseStoredRate(
            SettingKey<BigDecimal> key,
            SettingBo setting) {
        Preconditions.checkError(setting != null,
                messages.get("system.setting.value.missing"));
        try {
            BigDecimal value = key.parse(setting.getValue());
            if (!key.format(value).equals(setting.getValue())) {
                throw new IllegalArgumentException("Non-canonical stored Setting percentage");
            }
            return value;
        } catch (IllegalArgumentException exception) {
            throw new UnknownErrorException(
                    messages.get("system.setting.value.invalid"), exception);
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
                    messages.get("system.setting.value.invalid"), exception);
        }
    }

    private String canonicalRate(SettingKey<BigDecimal> key, String value) {
        try {
            String formatted = key.format(key.parse(value));
            if (!formatted.equals(value)) {
                throw new IllegalArgumentException("Non-canonical Setting percentage");
            }
            return formatted;
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    messages.get("system.setting.percentage.invalid"), exception);
        }
    }

    private <T> String canonicalValue(SettingKey<T> key, String value) {
        try {
            String formatted = key.format(key.parse(value));
            if (!formatted.equals(value)) {
                throw new IllegalArgumentException("Non-canonical Setting value");
            }
            return formatted;
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    messages.get("system.setting.withdrawal.value.invalid"), exception);
        }
    }

    private String canonicalStoredValue(SettingKey<?> key, SettingBo setting) {
        try {
            return formatUnknownKey(key, setting.getValue());
        } catch (IllegalArgumentException exception) {
            throw new UnknownErrorException(
                    messages.get("system.setting.value.invalid"), exception);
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
                messages.get("system.setting.update.failed"));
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
                    messages.get("system.setting.update.failed"));
        } else if (current == null) {
            SettingBo created = new SettingBo();
            created.setName(key.getName());
            created.setValue(key.format(newValue));
            Preconditions.checkError(settingDao.insert(created) == 1,
                    messages.get("system.setting.update.failed"));
        } else {
            current.setValue(key.format(newValue));
            Preconditions.checkError(settingDao.updateById(current) == 1,
                    messages.get("system.setting.update.failed"));
        }

        SettingLogBo log = new SettingLogBo();
        log.setName(key.getName());
        log.setOldValue(oldValue);
        log.setNewValue(newValue);
        log.setAdminId(adminId);
        Preconditions.checkError(settingLogDao.insert(log) == 1,
                messages.get("system.setting.update.failed"));
    }

    private void validateTelegramLink(String value) {
        if (value == null) {
            return;
        }
        Preconditions.checkArgument(value.codePointCount(0, value.length()) <= 4000,
                messages.get("system.setting.telegram.invalid"));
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
                    messages.get("system.setting.telegram.invalid"));
        } catch (URISyntaxException exception) {
            throw new InvalidArgumentException(
                    messages.get("system.setting.telegram.invalid"), exception);
        }
    }

    private void validateSupportHours(String value) {
        Preconditions.checkArgument(value != null
                        && !value.isBlank()
                        && value.codePointCount(0, value.length()) <= 4000,
                messages.get("system.setting.supportHours.invalid"));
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
