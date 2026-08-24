package com.gnilc.fission.payment.strategy.exception;

/** Provider I/O 已开始，但响应不足以建立可信业务结论。 */
public final class PaymentInitiationUncertainException
        extends PaymentInitiationException {
    public PaymentInitiationUncertainException(
            String diagnostic,
            Throwable cause) {
        super(diagnostic, cause);
    }
}
