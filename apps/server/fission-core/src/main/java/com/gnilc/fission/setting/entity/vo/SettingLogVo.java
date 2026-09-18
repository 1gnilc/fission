package com.gnilc.fission.setting.entity.vo;

import lombok.Data;

import java.time.Instant;

/** 配置变更前后值、执行管理员及时间的审计输出。 */
@Data
public class SettingLogVo {
    /** 记录主键。 */
    private Long id;

    /** 记录创建时间，使用 UTC 时间点。 */
    private Instant createTime;

    /** 配置的唯一注册名称。 */
    private String name;

    /** 变更前的规范配置字符串；新增尚不存在的配置时可为 null。 */
    private String oldValue;

    /** 变更后的规范配置字符串；删除可选配置时为 null。 */
    private String newValue;

    /** 执行变更的管理员主键，与 RBAC 用户主键不同。 */
    private Long adminId;
}
