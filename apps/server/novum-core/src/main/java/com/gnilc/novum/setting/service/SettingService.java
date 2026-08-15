package com.gnilc.novum.setting.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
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
import com.gnilc.novum.setting.entity.dto.RegSettingDto;
import com.gnilc.novum.setting.entity.dto.SettingLogPageDto;
import com.gnilc.novum.setting.entity.vo.CustomerSupportSettingsVo;
import com.gnilc.novum.setting.entity.vo.RegSettingVo;
import com.gnilc.novum.setting.entity.vo.SettingLogVo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Objects;

/** 读取 typed Settings、管理 Reg Setting 并查询不可变 Setting Logs。 */
@Service
public class SettingService {
    private final SettingDao settingDao;
    private final SettingLogDao settingLogDao;
    private final AdminService adminService;
    private final UserContextService userContextService;
    private final I18nMessageService messages;

    /** 创建 Setting 应用服务。 */
    public SettingService(
            SettingDao settingDao,
            SettingLogDao settingLogDao,
            AdminService adminService,
            UserContextService userContextService,
            I18nMessageService messages) {
        this.settingDao = settingDao;
        this.settingLogDao = settingLogDao;
        this.adminService = adminService;
        this.userContextService = userContextService;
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
