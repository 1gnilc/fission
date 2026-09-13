package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.payment.strategy.exception.PaymentChannelStrategyContractException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationNotSentException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.withdrawal.entity.vo.TransferInitiationVo;
import org.redisson.api.RLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WithdrawalTransferInitiationExecutor {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            WithdrawalTransferInitiationExecutor.class);

    private final WithdrawalTransferService transfers;
    private final WithdrawalTransferInitiationLock initiationLock;
    private final PaymentChannelStrategyRegistry strategyRegistry;
    private final I18nMessageService messages;

    public WithdrawalTransferInitiationExecutor(
            WithdrawalTransferService transfers,
            WithdrawalTransferInitiationLock initiationLock,
            PaymentChannelStrategyRegistry strategyRegistry,
            I18nMessageService messages) {
        this.transfers = transfers;
        this.initiationLock = initiationLock;
        this.strategyRegistry = strategyRegistry;
        this.messages = messages;
    }

    @Transactional(propagation = Propagation.NEVER)
    public TransferInitiationVo initiate(
            Long withdrawalId,
            Long paymentChannelId) {
        return invoke(
                transfers.createAttempt(withdrawalId, paymentChannelId),
                true);
    }

    @Transactional(propagation = Propagation.NEVER)
    public TransferInitiationVo retry(Long withdrawalId, String expectedTransactionNo) {
        return invoke(transfers.resumeAttempt(withdrawalId, expectedTransactionNo), false);
    }

    private TransferInitiationVo invoke(
            WithdrawalTransferService.AttemptHandle handle,
            boolean firstInvocation) {
        String transactionNo = handle.getTransactionNo();
        RLock lock = initiationLock.get(transactionNo);
        boolean acquired = lock.tryLock();
        Preconditions.checkCondition(acquired,
                messages.get(
                        "system.withdrawal.transfer.initiation.inProgress"));
        try {
            WithdrawalTransferService.PreparedTransfer prepared =
                    transfers.prepareInvocation(handle);
            PaymentChannelStrategy strategy = strategyRegistry.require(
                    prepared.getProvider());
            try {
                TransferInitiationResult result = strategy.initiateTransfer(
                        prepared.getRequest());
                transfers.recordAccepted(handle, result);
                return response(transactionNo, result);
            } catch (PaymentInitiationNotSentException exception) {
                if (!firstInvocation) {
                    throw new PaymentChannelStrategyContractException(
                            "NotSent occurred while retrying an uncertain Attempt",
                            exception);
                }
                transfers.recordDefinitelyNotSent(
                        handle, preciseDiagnostic(exception));
                LOGGER.warn(
                        "Transfer initiation was not sent: transactionNo={}",
                        transactionNo);
                throw new IllegalConditionException(
                        messages.get(
                                "system.withdrawal.transfer.initiation.notSent"),
                        exception);
            } catch (PaymentInitiationRejectedException exception) {
                transfers.recordRejected(
                        handle, exception.getSanitizedProviderReason());
                LOGGER.warn(
                        "Transfer initiation was rejected: transactionNo={}",
                        transactionNo);
                throw new IllegalConditionException(
                        messages.get(
                                "system.withdrawal.transfer.initiation.rejected"),
                        exception);
            } catch (PaymentInitiationUncertainException exception) {
                transfers.recordUncertain(
                        handle, preciseDiagnostic(exception));
                LOGGER.error(
                        "Transfer initiation result is uncertain: transactionNo={}",
                        transactionNo,
                        exception);
                throw new IllegalConditionException(
                        messages.get(
                                "system.withdrawal.transfer.initiation.uncertain"),
                        exception);
            } catch (PaymentInitiationException exception) {
                throw new PaymentChannelStrategyContractException(
                        "Unsupported PaymentInitiationException subtype",
                        exception);
            }
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private TransferInitiationVo response(
            String transactionNo,
            TransferInitiationResult result) {
        TransferInitiationVo response = new TransferInitiationVo();
        response.setTransactionNo(transactionNo);
        response.setProviderTransactionNo(result.getProviderTransactionNo());
        return response;
    }

    private String preciseDiagnostic(PaymentInitiationException exception) {
        Throwable cause = exception.getCause();
        if (cause != null
                && cause.getMessage() != null
                && !cause.getMessage().isBlank()) {
            return cause.getMessage();
        }
        return exception.getMessage();
    }
}
