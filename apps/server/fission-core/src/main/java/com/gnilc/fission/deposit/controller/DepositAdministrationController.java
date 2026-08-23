package com.gnilc.fission.deposit.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.deposit.entity.dto.DepositAmountOptionDto;
import com.gnilc.fission.deposit.entity.vo.DepositAmountOptionVo;
import com.gnilc.fission.deposit.service.DepositAmountOptionService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Admin Deposit 配置 API。 */
@RestController
@RequestMapping
public class DepositAdministrationController {
    private final DepositAmountOptionService depositAmountOptionService;

    public DepositAdministrationController(
            DepositAmountOptionService depositAmountOptionService) {
        this.depositAmountOptionService = depositAmountOptionService;
    }

    @PostMapping("/deposit-amount-option/list")
    public R<List<DepositAmountOptionVo>> getAmountOptionList() {
        return R.success(depositAmountOptionService.getList());
    }

    @PostMapping("/deposit-amount-option/create")
    public R<Long> createAmountOption(@RequestBody DepositAmountOptionDto dto) {
        return R.success(depositAmountOptionService.create(dto));
    }

    @PostMapping("/deposit-amount-option/update/{optionId}")
    public R<?> updateAmountOption(
            @PathVariable("optionId") Long optionId,
            @RequestBody DepositAmountOptionDto dto) {
        depositAmountOptionService.update(optionId, dto);
        return R.success();
    }

    @PostMapping("/deposit-amount-option/remove/{optionId}")
    public R<?> removeAmountOption(@PathVariable("optionId") Long optionId) {
        depositAmountOptionService.remove(optionId);
        return R.success();
    }
}
