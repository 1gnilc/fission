package com.gnilc.novum.setting.controller;

import com.gnilc.common.utils.R;
import com.gnilc.novum.setting.entity.vo.CustomerSupportSettingsVo;
import com.gnilc.novum.setting.service.SettingService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public Customer Support Settings API. */
@RestController
@RequestMapping("/content/customer-support")
public class CustomerSupportController {
    private final SettingService settingService;

    public CustomerSupportController(SettingService settingService) {
        this.settingService = settingService;
    }

    @PostMapping
    public R<CustomerSupportSettingsVo> getCustomerSupportSettings() {
        return R.success(settingService.getCustomerSupportSettings());
    }
}
