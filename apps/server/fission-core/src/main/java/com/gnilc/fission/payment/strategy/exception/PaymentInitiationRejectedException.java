package com.gnilc.fission.payment.strategy.exception;

import com.gnilc.fission.payment.PaymentErrorSanitizer;
import lombok.Getter;

/** Provider 响应已通过验签和订单绑定，并明确给出本次执行最终失败或拒绝。 */
@Getter
public final class PaymentInitiationRejectedException
        extends PaymentInitiationException {
    /** Provider 提供的已脱敏拒绝原因；Provider 未给出时为 {@code null}。 */
    private final String sanitizedProviderReason;

    public PaymentInitiationRejectedException(
            String diagnostic,
            String providerReason,
            Throwable cause) {
        super(diagnostic, cause);
        this.sanitizedProviderReason = providerReason == null
                ? null
                : PaymentErrorSanitizer.sanitize(providerReason, null);
    }
}
