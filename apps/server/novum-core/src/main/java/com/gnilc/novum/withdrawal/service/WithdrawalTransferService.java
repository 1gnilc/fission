package com.gnilc.novum.withdrawal.service;

import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.strategy.PaymentChannelStrategy;
import com.gnilc.novum.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.novum.payment.strategy.TransferInitiationResult;
import com.gnilc.novum.payment.strategy.TransferInitiationStatus;
import com.gnilc.novum.withdrawal.entity.vo.TransferInitiationVo;
import org.springframework.stereotype.Service;

@Service
public class WithdrawalTransferService {
    private static final String UNCERTAIN = "Transfer initiation result is uncertain.";

    private final WithdrawalTransferClaimService claims;
    private final WithdrawalTransferResultService results;
    private final PaymentChannelStrategyRegistry strategies;

    public WithdrawalTransferService(
            WithdrawalTransferClaimService claims,
            WithdrawalTransferResultService results,
            PaymentChannelStrategyRegistry strategies) {
        this.claims = claims;
        this.results = results;
        this.strategies = strategies;
    }

    public TransferInitiationVo initiate(Long withdrawalId) {
        WithdrawalTransferClaim claim;
        try {
            claim = claims.claim(withdrawalId);
        } catch (RuntimeException exception) {
            results.recordPreClaimError(withdrawalId, exception.getMessage());
            throw exception;
        }
        PaymentTransactionBo transaction = claim.transaction();
        TransferInitiationResult result;
        try {
            PaymentChannelStrategy strategy = strategies.require(
                    transaction.getProvider());
            result = strategy.initiateTransfer(claim.request());
            if (result == null || result.status() == null) {
                result = uncertain();
            }
        } catch (RuntimeException exception) {
            result = uncertain();
        }
        results.record(transaction.getTransactionNo(), result);
        TransferInitiationVo response = new TransferInitiationVo();
        response.setTransactionNo(transaction.getTransactionNo());
        response.setStatus(result.status());
        response.setErrorMessage(result.errorMessage());
        return response;
    }

    private TransferInitiationResult uncertain() {
        return new TransferInitiationResult(
                TransferInitiationStatus.UNCERTAIN, null, UNCERTAIN);
    }
}
