package com.gnilc.fission.setting.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.setting.entity.dto.CustomerSupportSettingsDto;
import com.gnilc.fission.setting.entity.dto.PaymentSettingDto;
import com.gnilc.fission.setting.entity.dto.RegSettingDto;
import com.gnilc.fission.setting.entity.dto.ReferralLevelSettingDto;
import com.gnilc.fission.setting.entity.dto.SettingLogPageDto;
import com.gnilc.fission.setting.entity.dto.WithdrawalSettingDto;
import com.gnilc.fission.setting.entity.dto.WorkSettingDto;
import com.gnilc.fission.setting.entity.vo.CustomerSupportSettingsVo;
import com.gnilc.fission.setting.entity.vo.PaymentSettingVo;
import com.gnilc.fission.setting.entity.vo.RegSettingVo;
import com.gnilc.fission.setting.entity.vo.ReferralLevelSettingVo;
import com.gnilc.fission.setting.entity.vo.SettingLogVo;
import com.gnilc.fission.setting.entity.vo.WithdrawalSettingVo;
import com.gnilc.fission.setting.entity.vo.WorkSettingVo;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.setting.entity.dto.ComputeWalletSettingDto;
import com.gnilc.fission.setting.entity.vo.ComputeWalletSettingVo;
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

    @PostMapping("/compute-wallet")
    public R<ComputeWalletSettingVo> getComputeWalletSetting() {
        return R.success(settingService.getComputeWalletSetting());
    }
    @PostMapping("/compute-wallet/update")
    public R<?> updateComputeWalletSetting(@RequestBody ComputeWalletSettingDto dto) {
        settingService.updateComputeWalletSetting(dto);
        return R.success();
    }

    /** 查询 Reg Setting。 */
    @PostMapping("/reg")
    public R<RegSettingVo> getRegSetting() {
        return R.success(settingService.getRegSetting());
    }

    /** 更新 Reg Setting。 */
    @PostMapping("/reg/update")
    public R<?> updateRegSetting(@RequestBody RegSettingDto dto) {
        settingService.updateRegSetting(dto);
        return R.success();
    }

    @PostMapping("/payment")
    public R<PaymentSettingVo> getPaymentSetting() {
        return R.success(settingService.getPaymentSetting());
    }

    @PostMapping("/payment/update")
    public R<?> updatePaymentSetting(@RequestBody PaymentSettingDto dto) {
        settingService.updatePaymentSetting(dto);
        return R.success();
    }

    @PostMapping("/withdrawal")
    public R<WithdrawalSettingVo> getWithdrawalSetting() {
        return R.success(settingService.getWithdrawalSetting());
    }

    @PostMapping("/withdrawal/update")
    public R<?> updateWithdrawalSetting(@RequestBody WithdrawalSettingDto dto) {
        settingService.updateWithdrawalSetting(dto);
        return R.success();
    }

    /** 查询 Work Setting。 */
    @PostMapping("/work")
    public R<WorkSettingVo> getWorkSetting() {
        return R.success(settingService.getWorkSetting());
    }

    /** 原子更新 Work Setting。 */
    @PostMapping("/work/update")
    public R<?> updateWorkSetting(@RequestBody WorkSettingDto dto) {
        settingService.updateWorkSetting(dto);
        return R.success();
    }

    @PostMapping("/referral-level")
    public R<ReferralLevelSettingVo> getReferralLevelSetting() {
        return R.success(settingService.getReferralLevelSetting());
    }

    @PostMapping("/referral-level/update")
    public R<?> updateReferralLevelSetting(@RequestBody ReferralLevelSettingDto dto) {
        settingService.updateReferralLevelSetting(dto);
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
