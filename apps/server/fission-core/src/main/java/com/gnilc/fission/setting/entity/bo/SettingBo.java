package com.gnilc.fission.setting.entity.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** Setting 持久化记录。 */
@Data
@TableName("nv_setting")
public class SettingBo {
    /** 已注册的唯一 uppercase Setting 名称。 */
    @TableId(type = IdType.INPUT)
    private String name;

    /** 由对应 typed Setting 定义格式化的规范字符串值。 */
    private String value;
}
