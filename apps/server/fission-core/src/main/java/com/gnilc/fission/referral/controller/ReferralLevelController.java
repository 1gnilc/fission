package com.gnilc.fission.referral.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.setting.entity.vo.ReferralLevelSettingVo;
import com.gnilc.fission.setting.service.SettingService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Customer 可见 Referral Level Reward rates。 */
@RestController
@RequestMapping("/referral-level")
public class ReferralLevelController {
    private final SettingService settingService;

    public ReferralLevelController(SettingService settingService) {
        this.settingService = settingService;
    }

    @PostMapping("/rates")
    public R<ReferralLevelSettingVo> getRates() {
        return R.success(settingService.getReferralLevelSetting());
    }
}
