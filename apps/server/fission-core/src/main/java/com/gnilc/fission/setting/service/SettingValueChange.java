package com.gnilc.fission.setting.service;

import com.gnilc.fission.setting.SettingKey;
import com.gnilc.fission.setting.entity.bo.SettingBo;
import lombok.Value;

/** 已锁定并确认发生的 Setting 值变更。 */
@Value
class SettingValueChange {
    SettingKey<?> key;
    SettingBo current;
    String oldValue;
    String newValue;
}
