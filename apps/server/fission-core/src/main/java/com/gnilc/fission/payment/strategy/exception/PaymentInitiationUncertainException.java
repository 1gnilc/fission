package com.gnilc.fission.payment.strategy.exception;

/** 本次发起交换不能建立可信受理或拒绝结论，需要保留不确定执行状态。 */
public final class PaymentInitiationUncertainException
        extends PaymentInitiationException {
    public PaymentInitiationUncertainException(
            String diagnostic,
            Throwable cause) {
        super(diagnostic, cause);
    }
}
