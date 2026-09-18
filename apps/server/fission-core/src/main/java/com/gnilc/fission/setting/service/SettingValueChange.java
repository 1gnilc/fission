package com.gnilc.fission.setting.service;

import com.gnilc.fission.setting.SettingKey;
import com.gnilc.fission.setting.entity.bo.SettingBo;
import lombok.Value;

/** 加锁后确认发生的配置值变化，用于同一事务内持久化并追加审计。 */
@Value
class SettingValueChange {
    /** 本次发生变化的已注册配置定义。 */
    SettingKey<?> key;
    /** 已加锁的当前持久化记录；首次写入可选配置时为 null。 */
    SettingBo current;
    /** 变更前的规范配置字符串；新增尚不存在的配置时可为 null。 */
    String oldValue;
    /** 变更后的规范配置字符串；删除可选配置时为 null。 */
    String newValue;
}
