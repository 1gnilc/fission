package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.payment.strategy.exception.PaymentChannelStrategyContractException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationNotSentException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.withdrawal.entity.vo.TransferInitiationVo;
import org.redisson.api.RLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 提现代付发起编排层，负责锁、Strategy 调用、状态落库和 Admin 错误映射。
 */
@Service
public class WithdrawalTransferService {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            WithdrawalTransferService.class);
    private final WithdrawalTransferClaimService withdrawalTransferClaimService;
    private final WithdrawalTransferResultService withdrawalTransferResultService;
    private final WithdrawalTransferInitiationLock transferInitiationLock;
    private final PaymentChannelStrategyRegistry strategyRegistry;
    private final I18nMessageService i18nMessageService;

    public WithdrawalTransferService(
            WithdrawalTransferClaimService withdrawalTransferClaimService,
            WithdrawalTransferResultService withdrawalTransferResultService,
            WithdrawalTransferInitiationLock transferInitiationLock,
            PaymentChannelStrategyRegistry strategyRegistry,
            I18nMessageService i18nMessageService) {
        this.withdrawalTransferClaimService = withdrawalTransferClaimService;
        this.withdrawalTransferResultService = withdrawalTransferResultService;
        this.transferInitiationLock = transferInitiationLock;
        this.strategyRegistry = strategyRegistry;
        this.i18nMessageService = i18nMessageService;
    }

    /** 创建新的 IN_PROGRESS Attempt 后首次调用 Provider。 */
    public TransferInitiationVo initiate(
            Long withdrawalId, Long paymentChannelId) {
        WithdrawalTransferClaim claim = withdrawalTransferClaimService.create(
                withdrawalId, paymentChannelId);
        return invoke(
                claim.getTransaction().getTransactionNo(), withdrawalId, true);
    }

    /** 对当前结果不确定的 Attempt 重新调用 Provider，不创建新 Attempt。 */
    public TransferInitiationVo retry(Long withdrawalId) {
        WithdrawalTransferClaim claim =
                withdrawalTransferClaimService.loadForInvocation(withdrawalId);
        return invoke(
                claim.getTransaction().getTransactionNo(), withdrawalId, false);
    }

    private TransferInitiationVo invoke(
            String transactionNo,
            Long withdrawalId,
            boolean firstInvocation) {
        // Redis/Redisson 异常不在功能代码兜底；只有正常锁竞争映射为业务提示。
        RLock lock = transferInitiationLock.get(transactionNo);
        boolean acquired = lock.tryLock();
        Preconditions.checkCondition(acquired,
                i18nMessageService.get(
                        "system.withdrawal.transfer.initiation.inProgress"));
        try {
            WithdrawalTransferClaim current =
                    withdrawalTransferClaimService.loadForInvocation(withdrawalId);
            Preconditions.checkCondition(transactionNo.equals(
                            current.getTransaction().getTransactionNo()),
                    i18nMessageService.get("system.withdrawal.state.changed"));
            PaymentTransactionBo transaction = current.getTransaction();
            PaymentChannelStrategy strategy = strategyRegistry.require(
                    transaction.getProvider());
            try {
                TransferInitiationResult result = strategy.initiateTransfer(
                        current.getRequest());
                requireApplied(withdrawalTransferResultService.recordAccepted(
                        transactionNo, result));
                return response(transactionNo, result);
            } catch (PaymentInitiationNotSentException exception) {
                // 同一不确定 Attempt 的重试不应再出现“确定未发送”，否则属于合同冲突。
                if (!firstInvocation) {
                    throw new PaymentChannelStrategyContractException(
                            "NotSent occurred while retrying an uncertain Attempt",
                            exception);
                }
                requireApplied(withdrawalTransferResultService
                        .recordFailedAndRetryPending(
                                transactionNo,
                                exception.getMessage()));
                LOGGER.warn(
                        "Transfer initiation was not sent: transactionNo={}",
                        transactionNo);
                throw new IllegalConditionException(
                        i18nMessageService.get(
                                "system.withdrawal.transfer.initiation.notSent"),
                        exception);
            } catch (PaymentInitiationRejectedException exception) {
                requireApplied(withdrawalTransferResultService
                        .recordFailedAndRetryPending(
                                transactionNo,
                                exception.getSanitizedProviderReason()));
                LOGGER.warn(
                        "Transfer initiation was rejected: transactionNo={}",
                        transactionNo);
                throw new IllegalConditionException(
                        i18nMessageService.get(
                                "system.withdrawal.transfer.initiation.rejected"),
                        exception);
            } catch (PaymentInitiationUncertainException exception) {
                // 只记录诊断，保持 TRANSFER_INITIATING + IN_PROGRESS，禁止自动新发。
                requireApplied(withdrawalTransferResultService.recordUncertain(
                        transactionNo, exception.getMessage()));
                LOGGER.error(
                        "Transfer initiation result is uncertain: transactionNo={}",
                        transactionNo,
                        exception);
                throw new IllegalConditionException(
                        i18nMessageService.get(
                                "system.withdrawal.transfer.initiation.uncertain"),
                        exception);
            } catch (PaymentInitiationException exception) {
                throw new PaymentChannelStrategyContractException(
                        "Unsupported PaymentInitiationException subtype",
                        exception);
            }
        } finally {
            // 只释放当前线程实际持有的锁，不吞并加锁或解锁系统异常。
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private TransferInitiationVo response(
            String transactionNo, TransferInitiationResult result) {
        TransferInitiationVo response = new TransferInitiationVo();
        response.setTransactionNo(transactionNo);
        response.setProviderTransactionNo(result.getProviderTransactionNo());
        return response;
    }

    private void requireApplied(TransferInitiationApplyResult result) {
        if (result == TransferInitiationApplyResult.STATE_CHANGED) {
            throw new IllegalConditionException(
                    i18nMessageService.get("system.withdrawal.state.changed"));
        }
    }

}
