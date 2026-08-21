package com.gnilc.novum.withdrawal.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalPageDto;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalSubmitDto;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalConfigVo;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalVo;
import com.gnilc.novum.withdrawal.service.WithdrawalService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Customer Withdrawal submit/history/detail API。 */
@RestController
@RequestMapping("/withdrawal")
public class WithdrawalController {
    private final WithdrawalService withdrawalService;

    public WithdrawalController(WithdrawalService withdrawalService) {
        this.withdrawalService = withdrawalService;
    }

    @PostMapping("/config")
    public R<WithdrawalConfigVo> getConfig() {
        return R.success(withdrawalService.getConfig());
    }

    @PostMapping("/submit")
    public R<WithdrawalVo> submit(@RequestBody WithdrawalSubmitDto dto) {
        return R.success(withdrawalService.submit(dto));
    }

    @PostMapping("/page")
    public R<PageResult<WithdrawalVo>> getPage(@RequestBody WithdrawalPageDto dto) {
        return R.success(withdrawalService.getPage(dto));
    }

    @PostMapping("/info/{id}")
    public R<WithdrawalVo> getDetail(@PathVariable("id") Long id) {
        return R.success(withdrawalService.getDetail(id));
    }
}
