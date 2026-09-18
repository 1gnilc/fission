package com.gnilc.fission.payment.strategy.exception;

/** 协议扩展实现或应用编排违反既定契约，不代表 Provider 已确认业务失败。 */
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
