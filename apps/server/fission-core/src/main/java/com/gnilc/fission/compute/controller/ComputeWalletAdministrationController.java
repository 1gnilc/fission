package com.gnilc.fission.compute.controller;
import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.compute.entity.dto.AdminComputeWalletPageDto;
import com.gnilc.fission.compute.entity.vo.ComputeWalletRecordVo;
import com.gnilc.fission.compute.service.ComputeWalletService;
import com.gnilc.fission.compute.service.ComputeWalletSettingService;
import com.gnilc.fission.compute.entity.dto.ComputeWalletSettingDto;
import com.gnilc.fission.compute.entity.vo.ComputeWalletSettingVo;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/compute-wallet-admin")
public class ComputeWalletAdministrationController {
    private final ComputeWalletService wallets;
    private final ComputeWalletSettingService settings;
    public ComputeWalletAdministrationController(ComputeWalletService wallets, ComputeWalletSettingService settings) { this.wallets = wallets; this.settings = settings; }
    @PostMapping("/settings") public R<ComputeWalletSettingVo> settings() { return R.success(settings.getComputeWalletSetting()); }
    @PostMapping("/settings/update") public R<?> updateSettings(@RequestBody ComputeWalletSettingDto dto) { settings.updateComputeWalletSetting(dto); return R.success(); }
    @PostMapping("/page")
    public R<PageResult<ComputeWalletRecordVo>> page(@RequestBody AdminComputeWalletPageDto dto) {
        return R.success(wallets.adminPage(dto));
    }
}
