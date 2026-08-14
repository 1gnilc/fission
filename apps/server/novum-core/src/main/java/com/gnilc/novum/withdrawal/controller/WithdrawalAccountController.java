package com.gnilc.novum.withdrawal.controller;

import com.gnilc.common.utils.R;
import com.gnilc.novum.withdrawal.entity.dto.PaymentPasswordDto;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalAccountDto;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalAccountVo;
import com.gnilc.novum.withdrawal.service.WithdrawalAccountService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Customer Withdrawal Account API。 */
@RestController
@RequestMapping("/withdrawal-account")
public class WithdrawalAccountController {
    private final WithdrawalAccountService accounts;

    public WithdrawalAccountController(WithdrawalAccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping("/list")
    public R<List<WithdrawalAccountVo>> getList() {
        return R.success(accounts.getList());
    }

    @PostMapping("/create")
    public R<Long> create(@RequestBody WithdrawalAccountDto dto) {
        return R.success(accounts.create(dto));
    }

    @PostMapping("/update/{id}")
    public R<?> update(
            @PathVariable("id") Long id,
            @RequestBody WithdrawalAccountDto dto) {
        accounts.update(id, dto);
        return R.success();
    }

    @PostMapping("/remove/{id}")
    public R<?> remove(
            @PathVariable("id") Long id,
            @RequestBody PaymentPasswordDto dto) {
        accounts.remove(id, dto);
        return R.success();
    }
}
