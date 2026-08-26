package com.gnilc.fission.withdrawal.service;

import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationRequest;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import lombok.Value;

@Value
public class WithdrawalTransferClaim {
    WithdrawalBo withdrawal;
    PaymentTransactionBo transaction;
    TransferInitiationRequest request;
}
