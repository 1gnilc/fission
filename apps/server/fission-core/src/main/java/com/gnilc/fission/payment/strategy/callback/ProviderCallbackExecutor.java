package com.gnilc.fission.payment.strategy.callback;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.strategy.exception.PaymentChannelStrategyContractException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * Captures and finalizes one Provider Callback independently of its protocol.
 */
@Component
public final class ProviderCallbackExecutor {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            ProviderCallbackExecutor.class);

    private final ObjectMapper objectMapper;
    private final ProviderCallbackLogService callbackLogService;
    private final CallbackResponseWriter callbackResponseWriter;
    private final Clock clock;

    public ProviderCallbackExecutor(
            ObjectMapper objectMapper,
            ProviderCallbackLogService callbackLogService,
            CallbackResponseWriter callbackResponseWriter,
            Clock clock) {
        this.objectMapper = objectMapper;
        this.callbackLogService = callbackLogService;
        this.callbackResponseWriter = callbackResponseWriter;
        this.clock = clock;
    }

    /**
     * Captures a bounded request, delegates verified protocol handling, appends
     * one Callback Log, then attempts exactly one acknowledgement.
     */
    public void execute(
            PaymentProvider provider,
            PaymentOperation operation,
            Long paymentTransactionId,
            String transactionNo,
            HttpServletRequest request,
            HttpServletResponse response,
            CallbackHandler handler,
            AcknowledgementPolicy acknowledgementPolicy) {
        executePlanned(
                provider,
                operation,
                paymentTransactionId,
                transactionNo,
                request,
                response,
                snapshot -> completion(handler.process(snapshot)),
                acknowledgementPolicy);
    }

    /**
     * Variant for an existing strategy template that can deliberately take
     * over processing and return an already classified completion.
     */
    public void executePlanned(
            PaymentProvider provider,
            PaymentOperation operation,
            Long paymentTransactionId,
            String transactionNo,
            HttpServletRequest request,
            HttpServletResponse response,
            PlannedCallbackHandler handler,
            AcknowledgementPolicy acknowledgementPolicy) {
        long started = System.nanoTime();
        String phase = "REQUEST_CAPTURE";
        String reference = PaymentErrorSanitizer.transactionNo(transactionNo);
        LOGGER.info("event=payment.callback.started provider={} operation={} transactionNo={}",
                provider, operation, reference);
        ProviderCallbackRequestSnapshot snapshot = null;
        CallbackCompletion completion;
        try {
            LOGGER.debug("event=payment.callback.capture.started provider={} operation={} transactionNo={} "
                    + "method={} contentType={}",
                    provider, operation, reference,
                    request == null ? "missing" : safe(request.getMethod(), "missing"),
                    request == null ? "missing" : safe(request.getContentType(), "missing"));
            snapshot = ProviderCallbackRequestSnapshot.capture(
                    request, objectMapper, transactionNo);
            LOGGER.debug("event=payment.callback.captured provider={} operation={} transactionNo={} contentType={} "
                    + "truncated={} validationError={}",
                    provider, operation, reference,
                    safe(snapshot.getContentType(), "missing"), snapshot.isTruncated(),
                    snapshot.getValidationErrorCode());
            phase = "PROVIDER_PROCESSING";
            completion = handler.process(snapshot);
            if (completion == null) {
                throw new PaymentChannelStrategyContractException(
                        "Provider Callback Completion is missing");
            }
            if (completion.getLogResult() == null) {
                throw new PaymentChannelStrategyContractException(
                        "Provider Callback Log Result is missing");
            }
        } catch (InvalidPaymentCallbackException exception) {
            LOGGER.warn("event=payment.callback.invalid provider={} operation={} transactionNo={} phase={} "
                    + "reason={} stack={}",
                    provider, operation, reference, phase,
                    PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
            completion = invalidCompletion(exception.getMessage());
        } catch (Exception exception) {
            logProcessingFailure(
                    provider, operation, transactionNo, phase, exception);
            completion = processingFailedCompletion(
                    processingDiagnostic(exception));
        }
        var resultLogger = switch (completion.getLogResult()) {
            case INVALID, CONFLICT -> LOGGER.atWarn();
            case PROCESSING_FAILED -> LOGGER.atError();
            default -> LOGGER.atInfo();
        };
        resultLogger.log("event=payment.callback.processed provider={} operation={} transactionNo={} result={} "
                + "subTransactionId={} reason={} elapsedMs={}",
                provider, operation, reference, completion.getLogResult(),
                completion.getPaymentSubTransactionId(),
                safe(completion.getSanitizedDiagnostic(), "missing"),
                (System.nanoTime() - started) / 1_000_000);
        finalizeCallback(
                provider,
                operation,
                paymentTransactionId,
                transactionNo,
                response,
                snapshot,
                completion,
                acknowledgementPolicy,
                started);
    }

    private void finalizeCallback(
            PaymentProvider provider,
            PaymentOperation operation,
            Long paymentTransactionId,
            String transactionNo,
            HttpServletResponse response,
            ProviderCallbackRequestSnapshot snapshot,
            CallbackCompletion planned,
            AcknowledgementPolicy acknowledgementPolicy,
            long started) {
        String reference = PaymentErrorSanitizer.transactionNo(transactionNo);
        String phase = "ACK_PLAN";
        String logSave = "NOT_ATTEMPTED";
        String ackWrite = "NOT_ATTEMPTED";
        Integer plannedHttpStatus = null;
        Integer responseHttpStatus = null;
        CallbackCompletion responsePlan = planned;
        try {
            LOGGER.debug("event=payment.callback.ack.resolving provider={} operation={} transactionNo={} phase={} result={}",
                    provider, operation, reference, phase, planned.getLogResult());
            Acknowledgement acknowledgement = acknowledgementPolicy.resolve(
                    planned.getLogResult());
            if (acknowledgement == null) {
                throw new PaymentChannelStrategyContractException("Provider Callback Acknowledgement is missing");
            }
            plannedHttpStatus = acknowledgement.getHttpStatus();
            LOGGER.debug("event=payment.callback.ack.planned provider={} operation={} transactionNo={} plannedHttpStatus={}",
                    provider, operation, reference, plannedHttpStatus);
            phase = "LOG_SAVE";
            logSave = "FAILED";
            LOGGER.debug("event=payment.callback.log.saving provider={} operation={} transactionNo={} result={}",
                    provider, operation, reference, planned.getLogResult());
            if (!callbackLogService.appendIndependent(toCallbackLog(
                    paymentTransactionId, transactionNo, snapshot, planned, acknowledgement))) {
                throw new IllegalStateException("Provider Callback Log was not appended");
            }
            logSave = "SAVED";
            LOGGER.debug("event=payment.callback.log.saved provider={} operation={} transactionNo={} result={} "
                    + "plannedHttpStatus={}",
                    provider, operation, reference, planned.getLogResult(), plannedHttpStatus);
        } catch (Exception exception) {
            logFinalizationFailure(provider, operation, transactionNo, phase, exception);
            responsePlan = processingFailedCompletion("LOG_SAVE".equals(phase)
                    ? "CALLBACK_LOG_SAVE_FAILED" : "CALLBACK_ACK_PLAN_FAILED");
        }
        try {
            phase = "ACK_RESOLVE";
            LOGGER.debug("event=payment.callback.ack.resolving provider={} operation={} transactionNo={} phase={} result={}",
                    provider, operation, reference, phase, responsePlan.getLogResult());
            Acknowledgement acknowledgement = acknowledgementPolicy.resolve(
                    responsePlan.getLogResult());
            if (acknowledgement == null) {
                throw new PaymentChannelStrategyContractException("Provider Callback Acknowledgement is missing");
            }
            responseHttpStatus = acknowledgement.getHttpStatus();
            phase = "ACK_WRITE";
            ackWrite = "FAILED";
            LOGGER.debug("event=payment.callback.ack.writing provider={} operation={} transactionNo={} "
                    + "responseHttpStatus={}",
                    provider, operation, reference, responseHttpStatus);
            callbackResponseWriter.write(response, responseHttpStatus, acknowledgement.getBody());
            ackWrite = "COMPLETED";
        } catch (Exception exception) {
            logFinalizationFailure(provider, operation, transactionNo, phase, exception);
        }
        // A completed Servlet write is not confirmation that the Provider received the ACK.
        LOGGER.info("event=payment.callback.completed provider={} operation={} transactionNo={} businessResult={} "
                + "subTransactionId={} logSave={} ackResult={} plannedHttpStatus={} responseHttpStatus={} "
                + "ackWrite={} elapsedMs={}",
                provider, operation, reference, planned.getLogResult(), planned.getPaymentSubTransactionId(),
                logSave, responsePlan.getLogResult(), plannedHttpStatus, responseHttpStatus,
                ackWrite, (System.nanoTime() - started) / 1_000_000);
    }

    private ProviderCallbackLogBo toCallbackLog(
            Long paymentTransactionId,
            String transactionNo,
            ProviderCallbackRequestSnapshot snapshot,
            CallbackCompletion completion,
            Acknowledgement acknowledgement) {
        ProviderCallbackLogBo log = new ProviderCallbackLogBo();
        log.setCreateTime(clock.instant());
        log.setPaymentTransactionId(paymentTransactionId);
        log.setPaymentSubTransactionId(completion.getPaymentSubTransactionId());
        log.setTransactionNo(transactionNo);
        log.setPayload(snapshot == null ? "" : snapshot.getSanitizedPayload());
        log.setContentType(snapshot == null ? null : snapshot.getContentType());
        log.setResult(completion.getLogResult());
        log.setMessage(completion.getSanitizedDiagnostic());
        log.setHttpStatus(acknowledgement.getHttpStatus());
        log.setTruncated(snapshot != null && snapshot.isTruncated());
        return log;
    }

    private CallbackCompletion completion(PaymentSubTransactionResult result) {
        if (result == null) {
            throw new PaymentChannelStrategyContractException(
                    "Payment Sub-Transaction Result is missing");
        }
        if (result.getStatus() == null) {
            throw new PaymentChannelStrategyContractException(
                    "Payment Sub-Transaction Result Status is missing");
        }
        return switch (result.getStatus()) {
            case APPLIED -> new CallbackCompletion(
                    ProviderCallbackLogResult.APPLIED,
                    "APPLIED",
                    result.getSubTransactionId());
            case DUPLICATE -> new CallbackCompletion(
                    ProviderCallbackLogResult.DUPLICATE,
                    "DUPLICATE",
                    result.getSubTransactionId());
            case CONFLICT -> new CallbackCompletion(
                    ProviderCallbackLogResult.CONFLICT,
                    "CONFLICT",
                    result.getSubTransactionId());
        };
    }

    private CallbackCompletion invalidCompletion(String diagnostic) {
        return new CallbackCompletion(
                ProviderCallbackLogResult.INVALID,
                safe(diagnostic, "INVALID_CALLBACK"));
    }

    private CallbackCompletion processingFailedCompletion(String diagnostic) {
        return new CallbackCompletion(
                ProviderCallbackLogResult.PROCESSING_FAILED,
                safe(diagnostic, "PROCESSING_FAILED"));
    }

    private String processingDiagnostic(Exception exception) {
        if (exception instanceof PaymentChannelStrategyContractException) {
            return exception.getMessage();
        }
        if (exception instanceof InvalidArgumentException
                && exception.getCause() instanceof IllegalStateException
                && exception.getCause().getMessage() != null
                && !exception.getCause().getMessage().isBlank()) {
            return exception.getCause().getMessage();
        }
        return "CALLBACK_PROCESSING_FAILED";
    }

    private void logProcessingFailure(
            PaymentProvider provider,
            PaymentOperation operation,
            String transactionNo,
            String phase,
            Exception exception) {
        LOGGER.error("event=payment.callback.processing.failed provider={} operation={} transactionNo={} phase={} "
                + "reason={} stack={}",
                provider, operation, PaymentErrorSanitizer.transactionNo(transactionNo), phase,
                PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
    }

    private void logFinalizationFailure(
            PaymentProvider provider,
            PaymentOperation operation,
            String transactionNo,
            String phase,
            Exception exception) {
        LOGGER.error("event=payment.callback.finalization.failed provider={} operation={} transactionNo={} phase={} "
                + "reason={} stack={}",
                provider, operation, PaymentErrorSanitizer.transactionNo(transactionNo), phase,
                PaymentErrorSanitizer.reason(exception), PaymentErrorSanitizer.stackTrace(exception));
    }

    private String safe(String value, String fallback) {
        return PaymentErrorSanitizer.sanitize(value, fallback);
    }

    @FunctionalInterface
    public interface CallbackHandler {
        PaymentSubTransactionResult process(
                ProviderCallbackRequestSnapshot snapshot)
                throws InvalidPaymentCallbackException;
    }

    @FunctionalInterface
    public interface PlannedCallbackHandler {
        CallbackCompletion process(
                ProviderCallbackRequestSnapshot snapshot)
                throws InvalidPaymentCallbackException;
    }

    @FunctionalInterface
    public interface AcknowledgementPolicy {
        Acknowledgement resolve(ProviderCallbackLogResult result);
    }

    /** 按 Provider 协议和回调处理结果选择的 HTTP 确认响应。 */
    @Value
    public static class Acknowledgement {
        /** 计划写给 Provider 的 HTTP 状态码。 */
        int httpStatus;
        /** Provider 协议要求的确认响应正文。 */
        String body;
    }

    /** 业务处理完成后交给统一日志及 ACK 收尾的不可变计划。 */
    @Value
    public static class CallbackCompletion {
        /** 本次回调的日志处理分类，用于选择对应 ACK 策略。 */
        ProviderCallbackLogResult logResult;
        /** 已经脱敏的稳定诊断文本。 */
        String sanitizedDiagnostic;
        /** 关联的权威支付子交易 ID；没有可关联结果时为 {@code null}。 */
        Long paymentSubTransactionId;

        public CallbackCompletion(
                ProviderCallbackLogResult logResult,
                String sanitizedDiagnostic) {
            this(logResult, sanitizedDiagnostic, null);
        }

        public CallbackCompletion(
                ProviderCallbackLogResult logResult,
                String sanitizedDiagnostic,
                Long paymentSubTransactionId) {
            this.logResult = logResult;
            this.sanitizedDiagnostic = sanitizedDiagnostic;
            this.paymentSubTransactionId = paymentSubTransactionId;
        }
    }
}
