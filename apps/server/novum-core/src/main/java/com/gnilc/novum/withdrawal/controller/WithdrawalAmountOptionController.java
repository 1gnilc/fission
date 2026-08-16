package com.gnilc.novum.withdrawal.controller;

import com.gnilc.common.utils.R;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalAmountOptionDto;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalAmountOptionVo;
import com.gnilc.novum.withdrawal.service.WithdrawalAmountOptionService;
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
    private final WithdrawalAmountOptionService amountOptions;

    public WithdrawalAmountOptionController(WithdrawalAmountOptionService amountOptions) {
        this.amountOptions = amountOptions;
    }

    @PostMapping("/list")
    public R<List<WithdrawalAmountOptionVo>> getList() {
        return R.success(amountOptions.getList());
    }

    @PostMapping("/create")
    public R<Long> create(@RequestBody WithdrawalAmountOptionDto dto) {
        return R.success(amountOptions.create(dto));
    }

    @PostMapping("/update/{optionId}")
    public R<?> update(
            @PathVariable("optionId") Long optionId,
            @RequestBody WithdrawalAmountOptionDto dto) {
        amountOptions.update(optionId, dto);
        return R.success();
    }

    @PostMapping("/remove/{optionId}")
    public R<?> remove(@PathVariable("optionId") Long optionId) {
        amountOptions.remove(optionId);
        return R.success();
    }
}
