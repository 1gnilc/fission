package com.gnilc.fission.setting.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;

import java.math.BigDecimal;

import lombok.Data;

/** L1-L3 Referral Level Reward rate 输出。 */
@Data
public class ReferralLevelSettingVo {
    @FormatBigDecimal
    private BigDecimal level1Rate;
    @FormatBigDecimal
    private BigDecimal level2Rate;
    @FormatBigDecimal
    private BigDecimal level3Rate;
}
