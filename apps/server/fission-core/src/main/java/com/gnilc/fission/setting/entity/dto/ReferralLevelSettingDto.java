package com.gnilc.fission.setting.entity.dto;

import lombok.Data;

/** L1 至 L3 推荐层级奖励率的原子更新输入。 */
@Data
public class ReferralLevelSettingDto {
    /** L1 推荐层级奖励百分比的十进制字符串，范围 0（含）至 100（不含），最多两位有效小数。 */
    private String level1Rate;
    /** L2 推荐层级奖励百分比的十进制字符串，范围 0（含）至 100（不含），最多两位有效小数。 */
    private String level2Rate;
    /** L3 推荐层级奖励百分比的十进制字符串，范围 0（含）至 100（不含），最多两位有效小数。 */
    private String level3Rate;
}
