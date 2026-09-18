package com.gnilc.fission.payment.http;

import com.gnilc.fission.payment.PaymentErrorSanitizer;

/** HTTP 传输层已识别的超时、中断、I/O、响应超限或编码失败，保留原始异常原因。 */
public class PaymentProviderTransportException extends Exception {
    public PaymentProviderTransportException(String message) {
        this(message, null);
    }

    public PaymentProviderTransportException(String message, Throwable cause) {
        super(PaymentErrorSanitizer.sanitize(
                message, "PAYMENT_PROVIDER_TRANSPORT_FAILURE"), cause);
    }
}
