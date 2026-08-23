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

/** 不可变 Setting Log 持久化记录。 */
@Data
@TableName("nv_setting_log")
public class SettingLogBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** Setting Log 主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** Setting Log 创建时间。 */
    @TableField(fill = FieldFill.INSERT)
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
