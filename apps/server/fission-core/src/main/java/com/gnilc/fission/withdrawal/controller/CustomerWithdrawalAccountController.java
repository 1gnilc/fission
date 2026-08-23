package com.gnilc.fission.withdrawal.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.withdrawal.entity.dto.CustomerWithdrawalAccountDto;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalAccountVo;
import com.gnilc.fission.withdrawal.service.WithdrawalAccountService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Customer Administration 中的 Withdrawal Account API。 */
@RestController
@RequestMapping("/customer/withdrawal-account")
public class CustomerWithdrawalAccountController {
    private final WithdrawalAccountService withdrawalAccountService;

    public CustomerWithdrawalAccountController(
            WithdrawalAccountService withdrawalAccountService) {
        this.withdrawalAccountService = withdrawalAccountService;
    }

    /** 查询指定 Customer 的唯一 Withdrawal Account。 */
    @PostMapping("/{customerId}")
    public R<WithdrawalAccountVo> getForCustomer(
            @PathVariable("customerId") Long customerId) {
        return R.success(withdrawalAccountService.getForCustomer(customerId));
    }

    /** 创建或原地更新指定 Customer 的唯一 Withdrawal Account。 */
    @PostMapping("/save")
    public R<WithdrawalAccountVo> saveForCustomer(
            @RequestBody CustomerWithdrawalAccountDto dto) {
        return R.success(withdrawalAccountService.saveForCustomer(dto));
    }
}
