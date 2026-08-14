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
import com.gnilc.novum.setting.entity.dto.RegSettingDto;
import com.gnilc.novum.setting.entity.dto.SettingLogPageDto;
import com.gnilc.novum.setting.entity.vo.RegSettingVo;
import com.gnilc.novum.setting.entity.vo.SettingLogVo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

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
