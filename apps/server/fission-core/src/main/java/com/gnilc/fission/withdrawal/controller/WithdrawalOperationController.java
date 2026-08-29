package com.gnilc.fission.withdrawal.controller;

import com.gnilc.common.utils.R;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.withdrawal.entity.dto.AdminWithdrawalPageDto;
import com.gnilc.fission.withdrawal.entity.vo.AdminWithdrawalDetailVo;
import com.gnilc.fission.withdrawal.entity.vo.AdminWithdrawalVo;
import com.gnilc.fission.withdrawal.entity.dto.TransferReconciliationDto;
import com.gnilc.fission.withdrawal.entity.dto.TransferInitiationDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRecipientDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRejectionDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRemarkDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalTerminationDto;
import com.gnilc.fission.withdrawal.entity.vo.TransferChannelOptionVo;
import com.gnilc.fission.withdrawal.entity.vo.TransferInitiationVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalPendingCountVo;
import com.gnilc.fission.withdrawal.service.WithdrawalAdministrationService;
import com.gnilc.fission.payment.entity.vo.TransferOrderQueryVo;
import com.gnilc.fission.payment.service.PaymentQueryService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Admin Withdrawal 审核、Transfer 与 remark API。 */
@RestController
@RequestMapping("/withdrawal-admin")
public class WithdrawalOperationController {
    private final WithdrawalAdministrationService withdrawalAdministrationService;
    private final PaymentQueryService paymentQueryService;

    public WithdrawalOperationController(
            WithdrawalAdministrationService withdrawalAdministrationService,
            PaymentQueryService paymentQueryService) {
        this.withdrawalAdministrationService = withdrawalAdministrationService;
        this.paymentQueryService = paymentQueryService;
    }

    @PostMapping("/page")
    public R<PageResult<AdminWithdrawalVo>> getPage(
            @RequestBody AdminWithdrawalPageDto dto) {
        return R.success(withdrawalAdministrationService.getPage(dto));
    }

    @PostMapping("/pending-count")
    public R<WithdrawalPendingCountVo> getPendingCount() {
        return R.success(withdrawalAdministrationService.getPendingCount());
    }

    @PostMapping("/info/{id}")
    public R<AdminWithdrawalDetailVo> getDetail(@PathVariable("id") Long id) {
        return R.success(withdrawalAdministrationService.getDetail(id));
    }

    @PostMapping("/approve/{id}")
    public R<?> approve(@PathVariable("id") Long id) {
        withdrawalAdministrationService.approve(id);
        return R.success();
    }

    @PostMapping("/reject/{id}")
    public R<?> reject(
            @PathVariable("id") Long id,
            @RequestBody WithdrawalRejectionDto dto) {
        withdrawalAdministrationService.reject(id, dto);
        return R.success();
    }

    @PostMapping("/initiate-transfer/{id}")
    public R<TransferInitiationVo> initiateTransfer(
            @PathVariable("id") Long id,
            @RequestBody TransferInitiationDto dto) {
        return R.success(withdrawalAdministrationService.initiateTransfer(
                id, dto));
    }

    @PostMapping("/transfer-channels/{id}")
    public R<List<TransferChannelOptionVo>> getTransferChannels(
            @PathVariable("id") Long id) {
        return R.success(
                withdrawalAdministrationService.getTransferChannels(id));
    }

    @PostMapping("/retry-transfer/{id}")
    public R<TransferInitiationVo> retryTransfer(
            @PathVariable("id") Long id) {
        return R.success(
                withdrawalAdministrationService.retryTransfer(id));
    }

    @PostMapping("/query-transfer-order/{transactionNo}")
    public R<TransferOrderQueryVo> queryTransferOrder(
            @PathVariable("transactionNo") String transactionNo) {
        return R.success(
                paymentQueryService.queryTransferOrder(transactionNo));
    }

    @PostMapping("/confirm-transfer-acknowledged/{id}")
    public R<?> confirmTransferAcknowledged(
            @PathVariable("id") Long id,
            @RequestBody TransferReconciliationDto dto) {
        withdrawalAdministrationService.confirmTransferAcknowledged(id, dto);
        return R.success();
    }

    @PostMapping("/confirm-transfer-succeeded/{id}")
    public R<?> confirmTransferSucceeded(
            @PathVariable("id") Long id,
            @RequestBody TransferReconciliationDto dto) {
        withdrawalAdministrationService.confirmTransferSucceeded(id, dto);
        return R.success();
    }

    @PostMapping("/confirm-transfer-failed/{id}")
    public R<?> confirmTransferFailed(
            @PathVariable("id") Long id,
            @RequestBody TransferReconciliationDto dto) {
        withdrawalAdministrationService.confirmTransferFailed(id, dto);
        return R.success();
    }

    @PostMapping("/terminate-transfer/{id}")
    public R<?> terminateTransfer(
            @PathVariable("id") Long id,
            @RequestBody WithdrawalTerminationDto dto) {
        withdrawalAdministrationService.terminateTransfer(id, dto);
        return R.success();
    }

    @PostMapping("/recipient/{id}")
    public R<?> updateRecipient(
            @PathVariable("id") Long id,
            @RequestBody WithdrawalRecipientDto dto) {
        withdrawalAdministrationService.updateRecipient(id, dto);
        return R.success();
    }

    @PostMapping("/remark/{id}")
    public R<?> updateRemark(
            @PathVariable("id") Long id,
            @RequestBody WithdrawalRemarkDto dto) {
        withdrawalAdministrationService.updateRemark(id, dto);
        return R.success();
    }
}
