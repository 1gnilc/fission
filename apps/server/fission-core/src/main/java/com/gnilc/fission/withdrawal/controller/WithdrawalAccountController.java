package com.gnilc.fission.withdrawal.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalAccountDto;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalAccountVo;
import com.gnilc.fission.withdrawal.service.WithdrawalAccountService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Customer Withdrawal Account API。 */
@RestController
@RequestMapping("/withdrawal-account")
public class WithdrawalAccountController {
    private final WithdrawalAccountService withdrawalAccountService;

    public WithdrawalAccountController(WithdrawalAccountService withdrawalAccountService) {
        this.withdrawalAccountService = withdrawalAccountService;
    }

    @PostMapping("/query")
    public R<WithdrawalAccountVo> getCurrent() {
        return R.success(withdrawalAccountService.getCurrent());
    }

    @PostMapping("/bind")
    public R<?> bind(@RequestBody WithdrawalAccountDto dto) {
        withdrawalAccountService.bindCurrent(dto);
        return R.success();
    }
}
