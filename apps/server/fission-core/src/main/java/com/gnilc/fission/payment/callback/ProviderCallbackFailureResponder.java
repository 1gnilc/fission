package com.gnilc.fission.payment.callback;

import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** 只处理尚未进入 Provider 协议层的回调路由失败，记录响应是否写出。 */
@Component
final class ProviderCallbackFailureResponder {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            ProviderCallbackFailureResponder.class);

    /** 响应已提交时不再次写入；写入失败只记录该交付失败，不能回到业务层重试处理回调。 */
    void write(
            PaymentOperation operation,
            String transactionNo,
            int status,
            HttpServletResponse response) {
        try {
            if (response.isCommitted()) {
                LOGGER.warn("event=payment.callback.routing.ack.skipped operation={} transactionNo={} "
                        + "plannedHttpStatus={} reason=RESPONSE_ALREADY_COMMITTED",
                        operation, PaymentErrorSanitizer.transactionNo(transactionNo), status);
                return;
            }
            response.setStatus(status);
            response.setContentType("text/plain");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("failure");
            LOGGER.info("event=payment.callback.routing.ack.completed operation={} transactionNo={} responseHttpStatus={}",
                    operation, PaymentErrorSanitizer.transactionNo(transactionNo), status);
        } catch (IOException | RuntimeException exception) {
            LOGGER.error(
                    "event=payment.callback.routing.ack.failed operation={} transactionNo={} responseHttpStatus={} "
                            + "exception={} reason={} stack={}",
                    operation,
                    PaymentErrorSanitizer.transactionNo(transactionNo),
                    status,
                    exception.getClass().getSimpleName(),
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
        }
    }
}
