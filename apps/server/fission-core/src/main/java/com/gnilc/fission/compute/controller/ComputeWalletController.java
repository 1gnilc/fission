package com.gnilc.fission.compute.controller;
import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.compute.entity.dto.ComputeWalletPageDto;
import com.gnilc.fission.compute.entity.dto.ComputeWalletTransferDto;
import com.gnilc.fission.compute.entity.vo.ComputeWalletRecordVo;
import com.gnilc.fission.compute.entity.vo.ComputeWalletVo;
import com.gnilc.fission.compute.service.ComputeWalletService;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/compute-wallet")
public class ComputeWalletController {
    private final ComputeWalletService wallets;
    public ComputeWalletController(ComputeWalletService wallets) { this.wallets = wallets; }
    @PostMapping("/summary")
    public R<ComputeWalletVo> summary() { return R.success(wallets.summary()); }
    @PostMapping("/store")
    public R<?> store(@RequestBody ComputeWalletTransferDto dto) { wallets.store(dto); return R.success(); }
    @PostMapping("/take-out")
    public R<?> takeOut(@RequestBody ComputeWalletTransferDto dto) { wallets.takeOut(dto); return R.success(); }
    @PostMapping("/records")
    public R<PageResult<ComputeWalletRecordVo>> records(@RequestBody ComputeWalletPageDto dto) {
        return R.success(wallets.customerPage(dto));
    }
}
