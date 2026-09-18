package com.gnilc.fission.payment.strategy.exception;

/** 支付发起未正常返回的受检异常族，区分未发送、可信拒绝和结果不确定。 */
public abstract sealed class PaymentInitiationException
        extends PaymentChannelException
        permits PaymentInitiationNotSentException,
        PaymentInitiationRejectedException,
        PaymentInitiationUncertainException {
    PaymentInitiationException(String diagnostic, Throwable cause) {
        super(diagnostic, cause);
    }
}
