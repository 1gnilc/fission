package com.gnilc.fission.setting.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** Reg Setting 输出。 */
@Data
public class RegSettingVo {
    /** Reg Gift Amount。 */
    @FormatBigDecimal
    private BigDecimal regGiftAmount;

    /** 注册地无需警告的两位国家/地区代码。 */
    private List<String> normalRegistrationCountryCodes = List.of();
}
