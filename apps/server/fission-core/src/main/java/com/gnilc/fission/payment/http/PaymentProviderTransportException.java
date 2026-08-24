package com.gnilc.fission.payment.http;

import com.gnilc.fission.payment.PaymentErrorSanitizer;

/** HTTP Adapter 已识别的超时、中断、I/O、超限或编码异常。 */
public class PaymentProviderTransportException extends Exception {
    public PaymentProviderTransportException(String message) {
        this(message, null);
    }

    public PaymentProviderTransportException(String message, Throwable cause) {
        super(PaymentErrorSanitizer.sanitize(
                message, "PAYMENT_PROVIDER_TRANSPORT_FAILURE"), cause);
    }
}
