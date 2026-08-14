package com.gnilc.novum.withdrawal.controller;

import com.gnilc.common.utils.R;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalBankDto;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalBankVo;
import com.gnilc.novum.withdrawal.service.WithdrawalBankService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Admin Withdrawal Bank 管理与 Customer enabled catalog API。 */
@RestController
@RequestMapping("/withdrawal-bank")
public class WithdrawalBankController {
    private final WithdrawalBankService banks;

    public WithdrawalBankController(WithdrawalBankService banks) {
        this.banks = banks;
    }

    @PostMapping("/list")
    public R<List<WithdrawalBankVo>> getList() {
        return R.success(banks.getList(false));
    }

    @PostMapping("/enabled")
    public R<List<WithdrawalBankVo>> getEnabled() {
        return R.success(banks.getList(true));
    }

    @PostMapping("/create")
    public R<Long> create(@RequestBody WithdrawalBankDto dto) {
        return R.success(banks.create(dto));
    }

    @PostMapping("/update/{id}")
    public R<?> update(
            @PathVariable("id") Long id,
            @RequestBody WithdrawalBankDto dto) {
        banks.update(id, dto);
        return R.success();
    }

    @PostMapping("/remove/{id}")
    public R<?> remove(@PathVariable("id") Long id) {
        banks.remove(id);
        return R.success();
    }
}
