package com.gnilc.fission.setting.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.admin.entity.bo.AdminBo;
import com.gnilc.fission.admin.service.AdminService;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.setting.dao.SettingDao;
import com.gnilc.fission.setting.dao.SettingLogDao;
import com.gnilc.fission.setting.entity.bo.SettingBo;
import com.gnilc.fission.setting.entity.bo.SettingLogBo;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

/** 在调用方事务中应用 Setting 值变更并追加对应审计。 */
@Service
public class SettingChangeApplication {
    private final SettingDao settingDao;
    private final SettingLogDao settingLogDao;
    private final AdminService adminService;
    private final UserContextService userContextService;
    private final I18nMessageService i18nMessageService;

    /** 创建 Setting 变更应用服务。 */
    public SettingChangeApplication(
            SettingDao settingDao,
            SettingLogDao settingLogDao,
            AdminService adminService,
            UserContextService userContextService,
            I18nMessageService i18nMessageService) {
        this.settingDao = settingDao;
        this.settingLogDao = settingLogDao;
        this.adminService = adminService;
        this.userContextService = userContextService;
        this.i18nMessageService = i18nMessageService;
    }

    /** 按既定顺序持久化每项变化，并用同一变化事实追加 Setting Log。 */
    void apply(List<SettingValueChange> changes) {
        if (changes.isEmpty()) {
            return;
        }
        // 会话身份是 RBAC 用户；审计要求管理员主键，必须解析后再记录，不能直接保存主体 ID。
        AdminBo admin = adminService.getAdminByUserId(userContextService.getUserId());
        Preconditions.checkError(admin != null && admin.getId() != null,
                i18nMessageService.get("system.setting.admin.missing"));
        for (SettingValueChange change : changes) {
            persistValue(change);
            // 配置写入与审计插入属于调用方同一事务，审计失败不得留下无证据的配置变更。
            appendLog(change, admin.getId());
        }
    }

    /** 应用已锁定的变化；null 新值删除可选配置，非 null 按当前是否存在选择更新或新增。 */
    private void persistValue(SettingValueChange change) {
        SettingBo current = change.getCurrent();
        String name = change.getKey().getName();
        Preconditions.checkError(current == null || Objects.equals(current.getName(), name),
                i18nMessageService.get("system.setting.update.failed"));
        if (change.getNewValue() == null) {
            Preconditions.checkError(current != null
                            && settingDao.deleteById(name) == 1,
                    i18nMessageService.get("system.setting.update.failed"));
            return;
        }
        if (current == null) {
            SettingBo created = new SettingBo();
            created.setName(name);
            created.setValue(change.getNewValue());
            Preconditions.checkError(settingDao.insert(created) == 1,
                    i18nMessageService.get("system.setting.update.failed"));
            return;
        }
        current.setValue(change.getNewValue());
        Preconditions.checkError(settingDao.updateById(current) == 1,
                i18nMessageService.get("system.setting.update.failed"));
    }

    private void appendLog(SettingValueChange change, Long adminId) {
        SettingLogBo log = new SettingLogBo();
        log.setName(change.getKey().getName());
        log.setOldValue(change.getOldValue());
        log.setNewValue(change.getNewValue());
        log.setAdminId(adminId);
        Preconditions.checkError(settingLogDao.insert(log) == 1,
                i18nMessageService.get("system.setting.update.failed"));
    }
}
