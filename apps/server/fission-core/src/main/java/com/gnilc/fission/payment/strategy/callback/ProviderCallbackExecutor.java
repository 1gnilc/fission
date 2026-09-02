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
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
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
        ProviderCallbackRequestSnapshot snapshot = null;
        CallbackCompletion completion;
        try {
            snapshot = ProviderCallbackRequestSnapshot.capture(
                    request, objectMapper);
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
            completion = invalidCompletion(exception.getMessage());
        } catch (Exception exception) {
            logProcessingFailure(
                    provider, operation, transactionNo, exception);
            completion = processingFailedCompletion(
                    processingDiagnostic(exception));
        }
        finalizeCallback(
                provider,
                operation,
                paymentTransactionId,
                transactionNo,
                response,
                snapshot,
                completion,
                acknowledgementPolicy);
    }

    private void finalizeCallback(
            PaymentProvider provider,
            PaymentOperation operation,
            Long paymentTransactionId,
            String transactionNo,
            HttpServletResponse response,
            ProviderCallbackRequestSnapshot snapshot,
            CallbackCompletion planned,
            AcknowledgementPolicy acknowledgementPolicy) {
        CallbackCompletion responsePlan = planned;
        try {
            Acknowledgement acknowledgement = acknowledgementPolicy.resolve(
                    planned.getLogResult());
            if (!callbackLogService.appendIndependent(toCallbackLog(
                    paymentTransactionId,
                    transactionNo,
                    snapshot,
                    planned,
                    acknowledgement))) {
                throw new IllegalStateException(
                        "Provider Callback Log was not appended");
            }
        } catch (Exception exception) {
            logFinalizationFailure(
                    provider,
                    operation,
                    transactionNo,
                    "LOG_SAVE",
                    exception);
            responsePlan = processingFailedCompletion(
                    "CALLBACK_LOG_SAVE_FAILED");
        }
        try {
            Acknowledgement acknowledgement = acknowledgementPolicy.resolve(
                    responsePlan.getLogResult());
            callbackResponseWriter.write(
                    response,
                    acknowledgement.getHttpStatus(),
                    acknowledgement.getBody());
        } catch (Exception exception) {
            logFinalizationFailure(
                    provider,
                    operation,
                    transactionNo,
                    "ACK_WRITE",
                    exception);
        }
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
            Exception exception) {
        LOGGER.error(
                "Provider Callback processing failed: provider={}, operation={}, transactionNo={}, exception={}",
                provider,
                operation,
                transactionNo,
                exception.getClass().getSimpleName(),
                exception);
    }

    private void logFinalizationFailure(
            PaymentProvider provider,
            PaymentOperation operation,
            String transactionNo,
            String phase,
            Exception exception) {
        LOGGER.error(
                "Provider Callback finalization failed: provider={}, operation={}, transactionNo={}, phase={}, exception={}, reason={}",
                provider,
                operation,
                transactionNo,
                phase,
                exception.getClass().getSimpleName(),
                safe(exception.getMessage(), "callback finalization failed"));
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

    /** Provider-specific HTTP acknowledgement selected from the log result. */
    @Value
    public static class Acknowledgement {
        int httpStatus;
        String body;
    }

    @Value
    public static class CallbackCompletion {
        ProviderCallbackLogResult logResult;
        String sanitizedDiagnostic;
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
