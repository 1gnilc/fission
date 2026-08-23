package com.gnilc.fission.setting.entity.dto;

import lombok.Data;

/** L1-L3 Referral Level Reward rate 原子更新输入。 */
@Data
public class ReferralLevelSettingDto {
    private String level1Rate;
    private String level2Rate;
    private String level3Rate;
}
