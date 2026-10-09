package com.gnilc.fission.compute.controller;
import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.compute.entity.dto.AdminComputeWalletPageDto;
import com.gnilc.fission.compute.entity.vo.ComputeWalletRecordVo;
import com.gnilc.fission.compute.service.ComputeWalletService;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/compute-wallet-admin")
public class ComputeWalletAdministrationController {
    private final ComputeWalletService wallets;
    public ComputeWalletAdministrationController(ComputeWalletService wallets) { this.wallets = wallets; }
    @PostMapping("/page")
    public R<PageResult<ComputeWalletRecordVo>> page(@RequestBody AdminComputeWalletPageDto dto) {
        return R.success(wallets.adminPage(dto));
    }
}
