package com.gnilc.novum.setting.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.novum.setting.entity.dto.CustomerSupportSettingsDto;
import com.gnilc.novum.setting.entity.dto.RegSettingDto;
import com.gnilc.novum.setting.entity.dto.SettingLogPageDto;
import com.gnilc.novum.setting.entity.vo.CustomerSupportSettingsVo;
import com.gnilc.novum.setting.entity.vo.RegSettingVo;
import com.gnilc.novum.setting.entity.vo.SettingLogVo;
import com.gnilc.novum.setting.service.SettingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Setting 管理和审计查询 API。
 */
@RestController
@RequestMapping("/setting")
public class SettingController {
    private final SettingService settingService;

    /** 创建 Setting API Controller。 */
    public SettingController(SettingService settingService) {
        this.settingService = settingService;
    }

    /** 查询 Reg Setting。 */
    @GetMapping("/reg")
    public R<RegSettingVo> getRegSetting() {
        return R.success(settingService.getRegSetting());
    }

    /** 更新 Reg Setting。 */
    @PostMapping("/reg/update")
    public R<?> updateRegSetting(@RequestBody RegSettingDto dto) {
        settingService.updateRegSetting(dto);
        return R.success();
    }

    /** Query Customer Support Settings for administration. */
    @PostMapping("/customer-support/query")
    public R<CustomerSupportSettingsVo> getCustomerSupportSettings() {
        return R.success(settingService.getCustomerSupportSettings());
    }

    /** Replace the complete Customer Support Settings group. */
    @PostMapping("/customer-support/update")
    public R<?> updateCustomerSupportSettings(
            @RequestBody CustomerSupportSettingsDto dto) {
        settingService.updateCustomerSupportSettings(dto);
        return R.success();
    }

    /** 分页查询不可变 Setting Logs。 */
    @PostMapping("/log/page")
    public R<PageResult<SettingLogVo>> getSettingLogPage(
            @RequestBody SettingLogPageDto dto) {
        return R.success(settingService.getSettingLogPage(dto));
    }
}
