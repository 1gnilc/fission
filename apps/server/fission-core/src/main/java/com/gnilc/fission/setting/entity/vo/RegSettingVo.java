package com.gnilc.fission.setting.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;

/** Reg Setting 输出。 */
@Data
public class RegSettingVo {
    /** Reg Gift Amount。 */
    @FormatBigDecimal
    private BigDecimal regGiftAmount;
}
