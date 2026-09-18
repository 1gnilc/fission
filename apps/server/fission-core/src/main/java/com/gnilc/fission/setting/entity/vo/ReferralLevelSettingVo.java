package com.gnilc.fission.setting.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;

import java.math.BigDecimal;

import lombok.Data;

/** 当前 L1 至 L3 推荐层级奖励率。 */
@Data
public class ReferralLevelSettingVo {
    /** L1 推荐层级奖励百分比，范围 0（含）至 100（不含），最多两位小数。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal level1Rate;
    /** L2 推荐层级奖励百分比，范围 0（含）至 100（不含），最多两位小数。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal level2Rate;
    /** L3 推荐层级奖励百分比，范围 0（含）至 100（不含），最多两位小数。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal level3Rate;
}
