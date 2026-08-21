package com.gnilc.novum.withdrawal.service;

import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.strategy.TransferInitiationRequest;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBo;
import lombok.Value;

@Value
public class WithdrawalTransferClaim {
    WithdrawalBo withdrawal;
    PaymentTransactionBo transaction;
    TransferInitiationRequest request;
}
