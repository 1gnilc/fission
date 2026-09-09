package com.gnilc.fission.setting.service;

import com.gnilc.fission.setting.SettingKey;
import lombok.Value;

/** 已校验并规范化、准备写入的 Setting 值。 */
@Value
class SettingValueUpdate {
    SettingKey<?> key;
    String newValue;
}
