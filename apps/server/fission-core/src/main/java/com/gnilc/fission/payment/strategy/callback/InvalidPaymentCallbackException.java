package com.gnilc.fission.payment.strategy.callback;

import com.gnilc.fission.payment.PaymentErrorSanitizer;

/** Callback 内容、签名或业务字段绑定不符合协议。 */
public class InvalidPaymentCallbackException extends Exception {
    public InvalidPaymentCallbackException(
            String diagnostic,
            Throwable cause) {
        super(PaymentErrorSanitizer.sanitize(
                diagnostic, "PAYMENT_CALLBACK_INVALID"), cause);
    }
}
