package com.gnilc.fission.payment.strategy.exception;

/** 发起支付未正常返回时的封闭异常族。 */
public abstract sealed class PaymentInitiationException
        extends PaymentChannelException
        permits PaymentInitiationNotSentException,
        PaymentInitiationRejectedException,
        PaymentInitiationUncertainException {
    PaymentInitiationException(String diagnostic, Throwable cause) {
        super(diagnostic, cause);
    }
}
