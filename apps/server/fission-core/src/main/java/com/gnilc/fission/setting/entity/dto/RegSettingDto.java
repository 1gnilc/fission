package com.gnilc.fission.setting.entity.dto;

import lombok.Data;

import java.util.List;

/** 注册赠金与正常地区配置的完整更新输入。 */
@Data
public class RegSettingDto {
    /** 注册赠金的非负 NGN 十进制字符串，最多两位有效小数、整数部分最多十七位。 */
    private String regGiftAmount;

    /** 正常注册或活跃地区的两位代码集合，持久化时转大写、去重并排序；空集合表示关闭地区异常提示，不限制注册。 */
    private List<String> normalRegistrationCountryCodes = List.of();
}
