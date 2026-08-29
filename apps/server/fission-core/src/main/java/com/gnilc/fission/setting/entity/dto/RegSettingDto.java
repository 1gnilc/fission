package com.gnilc.fission.setting.entity.dto;

import lombok.Data;

import java.util.List;

/** Reg Setting 完整更新输入。 */
@Data
public class RegSettingDto {
    /** Reg Gift Amount 的十进制输入值。 */
    private String regGiftAmount;

    /** 注册地无需警告的两位国家/地区代码。 */
    private List<String> normalRegistrationCountryCodes = List.of();
}
