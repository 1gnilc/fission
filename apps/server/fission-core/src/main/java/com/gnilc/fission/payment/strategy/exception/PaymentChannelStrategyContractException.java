package com.gnilc.fission.payment.strategy.exception;

/**
 * 表示 Strategy 扩展实现或应用编排违反既定合同，而不是 Provider 业务失败。
 */
public class PaymentChannelStrategyContractException extends IllegalStateException {
    public PaymentChannelStrategyContractException(String message) {
        super(message);
    }

    public PaymentChannelStrategyContractException(
            String message,
            Throwable cause) {
        super(message, cause);
    }
}
