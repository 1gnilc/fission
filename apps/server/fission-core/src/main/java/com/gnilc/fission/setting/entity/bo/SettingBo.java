package com.gnilc.fission.setting.entity.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 已注册运行时业务配置的持久化值。 */
@Data
@TableName("nv_setting")
public class SettingBo {
    /** 后端注册的唯一大写配置名称，作为持久化主键。 */
    @TableId(type = IdType.INPUT)
    private String name;

    /** 配置对应的规范字符串值。 */
    private String value;
}
