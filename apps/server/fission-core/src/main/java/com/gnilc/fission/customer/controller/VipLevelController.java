package com.gnilc.fission.customer.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.customer.entity.VipLevelSetting;
import com.gnilc.fission.customer.entity.vo.VipProgressVo;
import com.gnilc.fission.customer.service.VipLevelService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class VipLevelController {
    private final VipLevelService vipLevelService;

    @PostMapping("/setting/vip-level")
    public R<VipLevelSetting> getSetting() {
        return R.success(vipLevelService.getSetting());
    }

    @PostMapping("/setting/vip-level/update")
    public R<?> updateSetting(@RequestBody VipLevelSetting setting) {
        vipLevelService.updateSetting(setting);
        return R.success();
    }

    @PostMapping("/vip-level/progress")
    public R<VipProgressVo> currentProgress() {
        return R.success(vipLevelService.currentProgress());
    }
}
