package com.gnilc.fission.setting.service;

import com.gnilc.fission.setting.SettingKey;
import lombok.Value;

/** 已校验并规范化、等待加锁写入的配置值。 */
@Value
class SettingValueUpdate {
    /** 待更新的已注册配置定义。 */
    SettingKey<?> key;
    /** 通过对应配置定义校验、格式化后的待写入规范字符串。 */
    String newValue;
}
