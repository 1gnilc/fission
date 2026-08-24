package com.gnilc.fission.withdrawal.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalAmountOptionDto;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalAmountOptionVo;
import com.gnilc.fission.withdrawal.service.WithdrawalAmountOptionService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Admin Withdrawal Amount Option API。 */
@RestController
@RequestMapping("/withdrawal-amount-option")
public class WithdrawalAmountOptionController {
    private final WithdrawalAmountOptionService withdrawalAmountOptionService;

    public WithdrawalAmountOptionController(WithdrawalAmountOptionService withdrawalAmountOptionService) {
        this.withdrawalAmountOptionService = withdrawalAmountOptionService;
    }

    @PostMapping("/list")
    public R<List<WithdrawalAmountOptionVo>> getList() {
        return R.success(withdrawalAmountOptionService.getList());
    }

    @PostMapping("/create")
    public R<Long> create(@RequestBody WithdrawalAmountOptionDto dto) {
        return R.success(withdrawalAmountOptionService.create(dto));
    }

    @PostMapping("/update/{optionId}")
    public R<?> update(
            @PathVariable("optionId") Long optionId,
            @RequestBody WithdrawalAmountOptionDto dto) {
        withdrawalAmountOptionService.update(optionId, dto);
        return R.success();
    }

    @PostMapping("/remove/{optionId}")
    public R<?> remove(@PathVariable("optionId") Long optionId) {
        withdrawalAmountOptionService.remove(optionId);
        return R.success();
    }
}
