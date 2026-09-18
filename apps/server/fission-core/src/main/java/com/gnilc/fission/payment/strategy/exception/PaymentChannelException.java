package com.gnilc.fission.payment.strategy.exception;

import com.gnilc.fission.payment.PaymentErrorSanitizer;

/** 支付通道可识别失败的受检异常根类型，区分发起和查询失败。 */
public abstract sealed class PaymentChannelException extends Exception
        permits PaymentInitiationException, PaymentQueryException {
    protected PaymentChannelException(String diagnostic, Throwable cause) {
        super(PaymentErrorSanitizer.sanitize(
                diagnostic, "PAYMENT_CHANNEL_FAILURE"), cause);
    }
}
