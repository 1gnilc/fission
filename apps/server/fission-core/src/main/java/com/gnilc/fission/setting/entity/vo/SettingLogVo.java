package com.gnilc.fission.setting.entity.vo;

import lombok.Data;

import java.time.Instant;

/** Setting Log 输出。 */
@Data
public class SettingLogVo {
    /** Setting Log ID。 */
    private Long id;

    /** Setting Log 创建时间。 */
    private Instant createTime;

    /** 发生变更的 Setting 名称。 */
    private String name;

    /** 变更前的规范字符串值。 */
    private String oldValue;

    /** 变更后的规范字符串值。 */
    private String newValue;

    /** 执行变更的 Admin ID。 */
    private Long adminId;
}
