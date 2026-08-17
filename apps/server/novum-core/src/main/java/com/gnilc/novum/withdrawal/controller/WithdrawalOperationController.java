package com.gnilc.novum.withdrawal.controller;

import com.gnilc.common.utils.R;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.withdrawal.entity.dto.AdminWithdrawalPageDto;
import com.gnilc.novum.withdrawal.entity.vo.AdminWithdrawalDetailVo;
import com.gnilc.novum.withdrawal.entity.vo.AdminWithdrawalVo;
import com.gnilc.novum.withdrawal.entity.dto.TransferReconciliationDto;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalRejectionDto;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalRemarkDto;
import com.gnilc.novum.withdrawal.entity.vo.TransferInitiationVo;
import com.gnilc.novum.withdrawal.service.WithdrawalAdministrationService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin Withdrawal 审核、Transfer 与 remark API。 */
@RestController
@RequestMapping("/withdrawal-admin")
public class WithdrawalOperationController {
    private final WithdrawalAdministrationService operations;

    public WithdrawalOperationController(WithdrawalAdministrationService operations) {
        this.operations = operations;
    }

    @PostMapping("/page")
    public R<PageResult<AdminWithdrawalVo>> getPage(
            @RequestBody AdminWithdrawalPageDto dto) {
        return R.success(operations.getPage(dto));
    }

    @PostMapping("/info/{id}")
    public R<AdminWithdrawalDetailVo> getDetail(@PathVariable("id") Long id) {
        return R.success(operations.getDetail(id));
    }

    @PostMapping("/approve/{id}")
    public R<?> approve(@PathVariable("id") Long id) {
        operations.approve(id);
        return R.success();
    }

    @PostMapping("/reject/{id}")
    public R<?> reject(
            @PathVariable("id") Long id,
            @RequestBody WithdrawalRejectionDto dto) {
        operations.reject(id, dto);
        return R.success();
    }

    @PostMapping("/initiate-transfer/{id}")
    public R<TransferInitiationVo> initiateTransfer(
            @PathVariable("id") Long id) {
        return R.success(operations.initiateTransfer(id));
    }

    @PostMapping("/confirm-transfer-succeeded/{id}")
    public R<?> confirmTransferSucceeded(
            @PathVariable("id") Long id,
            @RequestBody TransferReconciliationDto dto) {
        operations.confirmTransferSucceeded(id, dto);
        return R.success();
    }

    @PostMapping("/confirm-transfer-failed/{id}")
    public R<?> confirmTransferFailed(
            @PathVariable("id") Long id,
            @RequestBody TransferReconciliationDto dto) {
        operations.confirmTransferFailed(id, dto);
        return R.success();
    }

    @PostMapping("/remark/{id}")
    public R<?> updateRemark(
            @PathVariable("id") Long id,
            @RequestBody WithdrawalRemarkDto dto) {
        operations.updateRemark(id, dto);
        return R.success();
    }
}
