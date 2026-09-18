package com.gnilc.fission.setting.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** 一次配置变化的不可变审计记录，保留前后值与管理员身份。 */
@Data
@TableName("nv_setting_log")
public class SettingLogBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 记录主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 记录创建时间，使用 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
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
