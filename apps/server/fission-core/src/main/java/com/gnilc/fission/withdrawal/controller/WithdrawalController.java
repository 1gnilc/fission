package com.gnilc.fission.withdrawal.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.payment.entity.vo.TransferOrderQueryVo;
import com.gnilc.fission.payment.service.PaymentQueryService;
import com.gnilc.fission.withdrawal.entity.dto.TransferAcknowledgementDto;
import com.gnilc.fission.withdrawal.entity.dto.TransferInitiationDto;
import com.gnilc.fission.withdrawal.entity.dto.TransferReconciliationDto;
import com.gnilc.fission.withdrawal.entity.dto.TransferRetryDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalQueryDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRecipientDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRejectionDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRemarkDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalSubmitDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalSummaryQueryDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalTerminationDto;
import com.gnilc.fission.withdrawal.entity.vo.TransferChannelOptionVo;
import com.gnilc.fission.withdrawal.entity.vo.TransferInitiationVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalConfigVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalDetailVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalPendingCountVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalSummaryVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalVo;
import com.gnilc.fission.withdrawal.service.WithdrawalService;
import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
public class WithdrawalController {
    private final WithdrawalService withdrawalService;
    private final PaymentQueryService paymentQueryService;

    public WithdrawalController(
            WithdrawalService withdrawalService,
            PaymentQueryService paymentQueryService) {
        this.withdrawalService = withdrawalService;
        this.paymentQueryService = paymentQueryService;
    }

    @PostMapping("/withdrawal/config")
    public R<WithdrawalConfigVo> getConfig() {
        return R.success(withdrawalService.getConfig());
    }

    @PostMapping("/withdrawal/submit")
    public R<WithdrawalSummaryVo> submit(@RequestBody WithdrawalSubmitDto dto) {
        return R.success(withdrawalService.submit(dto));
    }

    @PostMapping("/withdrawal/page")
    public R<PageResult<WithdrawalSummaryVo>> getSummaryPage(@RequestBody WithdrawalSummaryQueryDto dto) {
        return R.success(withdrawalService.getSummaryPage(dto));
    }

    @PostMapping("/withdrawal/info/{id}")
    public R<WithdrawalSummaryVo> getSummary(@PathVariable("id") Long id) {
        return R.success(withdrawalService.getSummary(id));
    }

    @PostMapping("/withdrawal-admin/page")
    public R<PageResult<WithdrawalVo>> getPage(
            @RequestBody WithdrawalQueryDto dto) {
        return R.success(withdrawalService.getPage(dto));
    }

    @PostMapping("/withdrawal-admin/pending-count")
    public R<WithdrawalPendingCountVo> getPendingCount() {
        return R.success(withdrawalService.getPendingCount());
    }

    @PostMapping("/withdrawal-admin/info/{id}")
    public R<WithdrawalDetailVo> getDetail(@PathVariable("id") Long id) {
        return R.success(withdrawalService.getDetail(id));
    }

    @PostMapping("/withdrawal-admin/approve/{id}")
    public R<?> approve(@PathVariable("id") Long id) {
        withdrawalService.approve(id);
        return R.success();
    }

    @PostMapping("/withdrawal-admin/reject/{id}")
    public R<?> reject(
            @PathVariable("id") Long id,
            @RequestBody WithdrawalRejectionDto dto) {
        withdrawalService.reject(id, dto);
        return R.success();
    }

    @PostMapping("/withdrawal-admin/initiate-transfer/{id}")
    public R<TransferInitiationVo> initiateTransfer(
            @PathVariable("id") Long id,
            @RequestBody TransferInitiationDto dto) {
        return R.success(withdrawalService.initiateTransfer(
                id, dto));
    }

    @PostMapping("/withdrawal-admin/transfer-channels/{id}")
    public R<List<TransferChannelOptionVo>> getTransferChannels(
            @PathVariable("id") Long id) {
        return R.success(
                withdrawalService.getTransferChannels(id));
    }

    @PostMapping("/withdrawal-admin/retry-transfer/{id}")
    public R<TransferInitiationVo> retryTransfer(
            @PathVariable("id") Long id,
            @RequestBody TransferRetryDto dto) {
        return R.success(
                withdrawalService.retryTransfer(id, dto));
    }

    @PostMapping("/withdrawal-admin/query-transfer-order/{transactionNo}")
    public R<TransferOrderQueryVo> queryTransferOrder(
            @PathVariable("transactionNo") String transactionNo) {
        return R.success(
                paymentQueryService.queryTransferOrder(transactionNo));
    }

    @PostMapping("/withdrawal-admin/confirm-transfer-acknowledged/{id}")
    public R<?> confirmTransferAcknowledged(
            @PathVariable("id") Long id,
            @RequestBody TransferAcknowledgementDto dto) {
        withdrawalService.confirmTransferAcknowledged(id, dto);
        return R.success();
    }

    @PostMapping("/withdrawal-admin/confirm-transfer-succeeded/{id}")
    public R<?> confirmTransferSucceeded(
            @PathVariable("id") Long id,
            @RequestBody TransferReconciliationDto dto) {
        withdrawalService.confirmTransferSucceeded(id, dto);
        return R.success();
    }

    @PostMapping("/withdrawal-admin/confirm-transfer-failed/{id}")
    public R<?> confirmTransferFailed(
            @PathVariable("id") Long id,
            @RequestBody TransferReconciliationDto dto) {
        withdrawalService.confirmTransferFailed(id, dto);
        return R.success();
    }

    @PostMapping("/withdrawal-admin/terminate-transfer/{id}")
    public R<?> terminateTransfer(
            @PathVariable("id") Long id,
            @RequestBody WithdrawalTerminationDto dto) {
        withdrawalService.terminateTransfer(id, dto);
        return R.success();
    }

    @PostMapping("/withdrawal-admin/recipient/{id}")
    public R<?> updateRecipient(
            @PathVariable("id") Long id,
            @RequestBody WithdrawalRecipientDto dto) {
        withdrawalService.updateRecipient(id, dto);
        return R.success();
    }

    @PostMapping("/withdrawal-admin/remark/{id}")
    public R<?> updateRemark(
            @PathVariable("id") Long id,
            @RequestBody WithdrawalRemarkDto dto) {
        withdrawalService.updateRemark(id, dto);
        return R.success();
    }
}
