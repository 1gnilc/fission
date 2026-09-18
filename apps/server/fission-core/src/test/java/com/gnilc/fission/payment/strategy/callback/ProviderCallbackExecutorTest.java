package com.gnilc.fission.payment.strategy.callback;

import com.fasterxml.jackson.databind.ObjectMapper;
import ch.qos.logback.classic.Level;
import com.gnilc.fission.payment.PaymentLogCapture;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.concurrent.atomic.AtomicInteger;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 分开验证回调业务结果、独立日志及 ACK 交付；其中任一交付失败不改写已应用的支付事实。 */
class ProviderCallbackExecutorTest {
    private static final Instant RECEIVED_AT =
            Instant.parse("2026-08-25T01:02:03Z");
    private static final String TRANSACTION_NO =
            "PT20260825010203000000000";

    @Test
    void appliedCallbackIsLoggedOnceBeforeItsAcknowledgement() throws Exception {
        ProviderCallbackLogService callbackLogService =
                mock(ProviderCallbackLogService.class);
        when(callbackLogService.appendIndependent(any())).thenReturn(true);
        CallbackResponseWriter responseWriter =
                spy(new CallbackResponseWriter());
        ProviderCallbackExecutor executor = new ProviderCallbackExecutor(
                new ObjectMapper(),
                callbackLogService,
                responseWriter,
                Clock.fixed(RECEIVED_AT, ZoneOffset.UTC));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContentType("application/x-www-form-urlencoded");
        request.addParameter("orderNo", TRANSACTION_NO);
        request.addParameter("sign", "sensitive-signature");
        MockHttpServletResponse response = new MockHttpServletResponse();

        executor.execute(
                PaymentProvider.NEKPAY,
                PaymentOperation.COLLECTION,
                77L,
                TRANSACTION_NO,
                request,
                response,
                snapshot -> {
                    assertThat(snapshot.requireSingleValueFields())
                            .containsEntry("orderNo", TRANSACTION_NO);
                    return applied();
                },
                ProviderCallbackExecutorTest::acknowledgement);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).isEqualTo("success");
        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getPaymentTransactionId()).isEqualTo(77L);
        assertThat(log.getValue().getPaymentSubTransactionId()).isEqualTo(88L);
        assertThat(log.getValue().getTransactionNo())
                .isEqualTo(TRANSACTION_NO);
        assertThat(log.getValue().getCreateTime()).isEqualTo(RECEIVED_AT);
        assertThat(log.getValue().getResult())
                .isEqualTo(ProviderCallbackLogResult.APPLIED);
        assertThat(log.getValue().getPayload())
                .contains("sign=%5BREDACTED%5D")
                .doesNotContain("sensitive-signature");
        InOrder order = inOrder(callbackLogService, responseWriter);
        order.verify(callbackLogService).appendIndependent(any());
        order.verify(responseWriter).write(response, 200, "success");
    }

    @Test
    void invalidCallbackIsLoggedOnceAndAcknowledgedAsInvalid()
            throws Exception {
        ProviderCallbackLogService callbackLogService =
                mock(ProviderCallbackLogService.class);
        when(callbackLogService.appendIndependent(any())).thenReturn(true);
        CallbackResponseWriter responseWriter =
                spy(new CallbackResponseWriter());
        ProviderCallbackExecutor executor = executor(
                callbackLogService, responseWriter);
        MockHttpServletResponse response = new MockHttpServletResponse();

        executor.execute(
                PaymentProvider.NEKPAY,
                PaymentOperation.COLLECTION,
                77L,
                TRANSACTION_NO,
                formRequest(),
                response,
                snapshot -> {
                    throw new InvalidPaymentCallbackException(
                            "CALLBACK_PROTOCOL_INVALID", null);
                },
                ProviderCallbackExecutorTest::acknowledgement);

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).isEqualTo("failure");
        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getResult())
                .isEqualTo(ProviderCallbackLogResult.INVALID);
        assertThat(log.getValue().getMessage())
                .isEqualTo("CALLBACK_PROTOCOL_INVALID");
    }

    @Test
    void callbackProcessingFailureDoesNotEscapeAndIsLoggedOnce()
            throws Exception {
        ProviderCallbackLogService callbackLogService =
                mock(ProviderCallbackLogService.class);
        when(callbackLogService.appendIndependent(any())).thenReturn(true);
        ProviderCallbackExecutor executor = executor(
                callbackLogService, new CallbackResponseWriter());
        MockHttpServletResponse response = new MockHttpServletResponse();

        executor.execute(
                PaymentProvider.NEKPAY,
                PaymentOperation.COLLECTION,
                77L,
                TRANSACTION_NO,
                formRequest(),
                response,
                snapshot -> {
                    throw new IllegalStateException("database unavailable");
                },
                ProviderCallbackExecutorTest::acknowledgement);

        assertThat(response.getStatus()).isEqualTo(500);
        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getResult())
                .isEqualTo(ProviderCallbackLogResult.PROCESSING_FAILED);
        assertThat(log.getValue().getMessage())
                .isEqualTo("CALLBACK_PROCESSING_FAILED");
    }

    @Test
    void logFailureChangesAcknowledgementWithoutAppendingAgain()
            throws Exception {
        ProviderCallbackLogService callbackLogService =
                mock(ProviderCallbackLogService.class);
        when(callbackLogService.appendIndependent(any())).thenReturn(false);
        CallbackResponseWriter responseWriter =
                spy(new CallbackResponseWriter());
        ProviderCallbackExecutor executor = executor(
                callbackLogService, responseWriter);
        MockHttpServletResponse response = new MockHttpServletResponse();

        executor.execute(
                PaymentProvider.NEKPAY,
                PaymentOperation.COLLECTION,
                77L,
                TRANSACTION_NO,
                formRequest(),
                response,
                snapshot -> applied(),
                ProviderCallbackExecutorTest::acknowledgement);

        verify(callbackLogService, times(1)).appendIndependent(any());
        verify(responseWriter, times(1)).write(response, 500, "failure");
    }

    @Test
    void acknowledgementFailureIsAttemptedOnlyOnce() throws Exception {
        ProviderCallbackLogService callbackLogService =
                mock(ProviderCallbackLogService.class);
        when(callbackLogService.appendIndependent(any())).thenReturn(true);
        CallbackResponseWriter responseWriter =
                mock(CallbackResponseWriter.class);
        doThrow(new IOException("client disconnected"))
                .when(responseWriter)
                .write(any(), anyInt(), anyString());
        ProviderCallbackExecutor executor = executor(
                callbackLogService, responseWriter);

        executor.execute(
                PaymentProvider.NEKPAY,
                PaymentOperation.COLLECTION,
                77L,
                TRANSACTION_NO,
                formRequest(),
                new MockHttpServletResponse(),
                snapshot -> applied(),
                ProviderCallbackExecutorTest::acknowledgement);

        verify(callbackLogService, times(1)).appendIndependent(any());
        verify(responseWriter, times(1))
                .write(any(), anyInt(), anyString());
    }

    @Test
    void missingPlannedCompletionBecomesLoggedProcessingFailure()
            throws Exception {
        ProviderCallbackLogService callbackLogService =
                mock(ProviderCallbackLogService.class);
        when(callbackLogService.appendIndependent(any())).thenReturn(true);
        ProviderCallbackExecutor executor = executor(
                callbackLogService, new CallbackResponseWriter());
        MockHttpServletResponse response = new MockHttpServletResponse();

        executor.executePlanned(
                PaymentProvider.NEKPAY,
                PaymentOperation.COLLECTION,
                77L,
                TRANSACTION_NO,
                formRequest(),
                response,
                snapshot -> null,
                ProviderCallbackExecutorTest::acknowledgement);

        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getResult())
                .isEqualTo(ProviderCallbackLogResult.PROCESSING_FAILED);
        assertThat(log.getValue().getMessage())
                .isEqualTo("Provider Callback Completion is missing");
        assertThat(response.getStatus()).isEqualTo(500);
    }

    @Test
    void missingPlannedLogResultIdentifiesTheFailedContract() throws Exception {
        ProviderCallbackLogService callbackLogService =
                mock(ProviderCallbackLogService.class);
        when(callbackLogService.appendIndependent(any())).thenReturn(true);
        ProviderCallbackExecutor executor = executor(
                callbackLogService, new CallbackResponseWriter());

        executor.executePlanned(
                PaymentProvider.NEKPAY,
                PaymentOperation.COLLECTION,
                77L,
                TRANSACTION_NO,
                formRequest(),
                new MockHttpServletResponse(),
                snapshot -> new ProviderCallbackExecutor.CallbackCompletion(
                        null, "unused"),
                ProviderCallbackExecutorTest::acknowledgement);

        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getMessage())
                .isEqualTo("Provider Callback Log Result is missing");
    }

    @Test
    void missingPaymentSubTransactionResultIdentifiesTheFailedContract()
            throws Exception {
        ProviderCallbackLogService callbackLogService =
                mock(ProviderCallbackLogService.class);
        when(callbackLogService.appendIndependent(any())).thenReturn(true);
        ProviderCallbackExecutor executor = executor(
                callbackLogService, new CallbackResponseWriter());

        executor.execute(
                PaymentProvider.NEKPAY,
                PaymentOperation.COLLECTION,
                77L,
                TRANSACTION_NO,
                formRequest(),
                new MockHttpServletResponse(),
                snapshot -> null,
                ProviderCallbackExecutorTest::acknowledgement);

        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getMessage())
                .isEqualTo("Payment Sub-Transaction Result is missing");
    }

    @Test
    void missingPaymentSubTransactionStatusIdentifiesTheFailedContract()
            throws Exception {
        ProviderCallbackLogService callbackLogService =
                mock(ProviderCallbackLogService.class);
        when(callbackLogService.appendIndependent(any())).thenReturn(true);
        ProviderCallbackExecutor executor = executor(
                callbackLogService, new CallbackResponseWriter());

        executor.execute(
                PaymentProvider.NEKPAY,
                PaymentOperation.COLLECTION,
                77L,
                TRANSACTION_NO,
                formRequest(),
                new MockHttpServletResponse(),
                snapshot -> new PaymentSubTransactionResult(null, null),
                ProviderCallbackExecutorTest::acknowledgement);

        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getMessage())
                .isEqualTo("Payment Sub-Transaction Result Status is missing");
    }

    @ParameterizedTest
    @EnumSource(ProviderCallbackLogResult.class)
    void everyProcessingResultIsVisibleWithoutDebugLogging(ProviderCallbackLogResult result) {
        ProviderCallbackLogService logs = mock(ProviderCallbackLogService.class);
        when(logs.appendIndependent(any())).thenReturn(true);
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            executor(logs, new CallbackResponseWriter()).executePlanned(
                    PaymentProvider.NEKPAY, PaymentOperation.COLLECTION, 77L, TRANSACTION_NO,
                    formRequest(), new MockHttpServletResponse(),
                    snapshot -> new ProviderCallbackExecutor.CallbackCompletion(result, "provider status", 88L),
                    ProviderCallbackExecutorTest::acknowledgement);
            Level expected = switch (result) {
                case INVALID, CONFLICT -> Level.WARN;
                case PROCESSING_FAILED -> Level.ERROR;
                default -> Level.INFO;
            };
            assertThat(capture.messages(expected)).anySatisfy(message -> assertThat(message)
                    .contains("event=payment.callback.processed", "result=" + result, "subTransactionId=88"));
            assertThat(capture.messages()).contains("businessResult=" + result, "logSave=SAVED",
                    "ackWrite=COMPLETED", "elapsedMs=", "transactionNo=" + TRANSACTION_NO)
                    .doesNotContain("sensitive-signature");
        }
    }

    /**
     * 分别令第一次 ACK 计划和第二次响应解析失败，检查实际停在哪个阶段。
     * <p>前者可能尚未写日志，后者可能根本没有尝试写响应；不能将“至多一次”误写成每次必定执行一次。</p>
     */
    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void acknowledgementPolicyFailureIsNotReportedAsStorageOrWriteFailure(int failedCall) throws Exception {
        ProviderCallbackLogService logs = mock(ProviderCallbackLogService.class);
        when(logs.appendIndependent(any())).thenReturn(true);
        CallbackResponseWriter writer = spy(new CallbackResponseWriter());
        AtomicInteger calls = new AtomicInteger();
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            executor(logs, writer).execute(PaymentProvider.NEKPAY, PaymentOperation.COLLECTION,
                    77L, TRANSACTION_NO, formRequest(), new MockHttpServletResponse(), snapshot -> applied(),
                    result -> {
                        if (calls.incrementAndGet() == failedCall) {
                            throw new IllegalStateException("policy failed secret=policy-secret",
                                    new IllegalArgumentException("sign=signature-value"));
                        }
                        return acknowledgement(result);
                    });
            assertThat(capture.messages(Level.ERROR)).singleElement().satisfies(message -> assertThat(message)
                    .contains("phase=" + (failedCall == 1 ? "ACK_PLAN" : "ACK_RESOLVE"),
                            "reason=policy failed", "Caused by:", "ProviderCallbackExecutorTest")
                    .doesNotContain("phase=LOG_SAVE", "phase=ACK_WRITE", "policy-secret", "signature-value"));
            assertThat(capture.messages()).contains("businessResult=APPLIED",
                    "logSave=" + (failedCall == 1 ? "NOT_ATTEMPTED" : "SAVED"),
                    "ackWrite=" + (failedCall == 1 ? "COMPLETED" : "NOT_ATTEMPTED"));
        }
        verify(logs, times(failedCall == 1 ? 0 : 1)).appendIndependent(any());
        verify(writer, times(failedCall == 1 ? 1 : 0)).write(any(), anyInt(), anyString());
    }

    /** 支付已经应用时，日志失败只改变 ACK 计划；分别断言业务结果、日志结果和实际响应状态。 */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void storageFailureKeepsAppliedResultAndExplainsTheFallbackAck(boolean throwsException) throws Exception {
        ProviderCallbackLogService logs = mock(ProviderCallbackLogService.class);
        if (throwsException) {
            when(logs.appendIndependent(any())).thenThrow(new IllegalStateException("database unavailable"));
        }
        CallbackResponseWriter writer = spy(new CallbackResponseWriter());
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            executor(logs, writer).execute(PaymentProvider.NEKPAY, PaymentOperation.COLLECTION,
                    77L, TRANSACTION_NO, formRequest(), response, snapshot -> applied(),
                    ProviderCallbackExecutorTest::acknowledgement);
            assertThat(capture.messages(Level.ERROR)).singleElement().asString().contains("phase=LOG_SAVE");
            assertThat(capture.messages()).contains("businessResult=APPLIED", "logSave=FAILED",
                    "ackResult=PROCESSING_FAILED", "plannedHttpStatus=200", "responseHttpStatus=500", "ackWrite=COMPLETED");
        }
        verify(logs).appendIndependent(any());
        verify(writer).write(response, 500, "failure");
    }

    /** 客户端断连不能改写已保存的支付诊断，且同一 Servlet 响应不应被再次写入。 */
    @Test
    void writeFailureKeepsSavedBusinessEvidenceAndDoesNotRetry() throws Exception {
        ProviderCallbackLogService logs = mock(ProviderCallbackLogService.class);
        when(logs.appendIndependent(any())).thenReturn(true);
        CallbackResponseWriter writer = mock(CallbackResponseWriter.class);
        doThrow(new IOException("client disconnected secret=private-secret"))
                .when(writer).write(any(), anyInt(), anyString());
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            executor(logs, writer).execute(PaymentProvider.NEKPAY, PaymentOperation.COLLECTION,
                    77L, TRANSACTION_NO, formRequest(), new MockHttpServletResponse(), snapshot -> applied(),
                    ProviderCallbackExecutorTest::acknowledgement);
            assertThat(capture.messages(Level.ERROR)).singleElement().asString()
                    .contains("phase=ACK_WRITE", "client disconnected", "java.io.IOException")
                    .doesNotContain("private-secret");
            assertThat(capture.messages()).contains("businessResult=APPLIED", "logSave=SAVED",
                    "plannedHttpStatus=200", "responseHttpStatus=200", "ackWrite=FAILED");
        }
        ArgumentCaptor<ProviderCallbackLogBo> saved = ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(logs).appendIndependent(saved.capture());
        assertThat(saved.getValue().getResult()).isEqualTo(ProviderCallbackLogResult.APPLIED);
        assertThat(saved.getValue().getHttpStatus()).isEqualTo(200);
        verify(writer).write(any(), anyInt(), anyString());
    }

    @Test
    void invalidCallbackIncludesTheCauseWithoutExposingPayloadSecrets() {
        ProviderCallbackLogService logs = mock(ProviderCallbackLogService.class);
        when(logs.appendIndependent(any())).thenReturn(true);
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            executor(logs, new CallbackResponseWriter()).execute(
                    PaymentProvider.NEKPAY, PaymentOperation.COLLECTION, 77L, TRANSACTION_NO,
                    formRequest(), new MockHttpServletResponse(), snapshot -> {
                        throw new InvalidPaymentCallbackException("CALLBACK_SIGNATURE_INVALID",
                                new IllegalArgumentException("secret=hidden-secret sign=hidden-signature"));
                    }, ProviderCallbackExecutorTest::acknowledgement);
            assertThat(capture.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                    .contains("CALLBACK_SIGNATURE_INVALID", "Caused by:", "IllegalArgumentException"));
            assertThat(capture.messages()).doesNotContain("hidden-secret", "hidden-signature", "sensitive-signature");
        }
    }

    @Test
    void requestReadFailureIsDistinguishedFromProviderProcessing() throws Exception {
        ProviderCallbackLogService logs = mock(ProviderCallbackLogService.class);
        when(logs.appendIndependent(any())).thenReturn(true);
        MockHttpServletRequest request = spy(formRequest());
        request.setContentType("application/json");
        when(request.getInputStream()).thenThrow(new IOException("body read failed"));
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            executor(logs, new CallbackResponseWriter()).execute(
                    PaymentProvider.NEKPAY, PaymentOperation.COLLECTION, 77L, TRANSACTION_NO,
                    request, new MockHttpServletResponse(), snapshot -> {
                        throw new AssertionError("Provider processing must not run");
                    }, ProviderCallbackExecutorTest::acknowledgement);
            assertThat(capture.messages(Level.ERROR)).anySatisfy(message -> assertThat(message)
                    .contains("phase=REQUEST_CAPTURE", "body read failed"));
        }
    }

    @Test
    void missingAcknowledgementIsReportedAsPolicyContractFailure() {
        ProviderCallbackLogService logs = mock(ProviderCallbackLogService.class);
        CallbackResponseWriter writer = mock(CallbackResponseWriter.class);
        AtomicInteger calls = new AtomicInteger();
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            executor(logs, writer).execute(PaymentProvider.NEKPAY, PaymentOperation.COLLECTION,
                    77L, TRANSACTION_NO, formRequest(), new MockHttpServletResponse(), snapshot -> applied(),
                    result -> calls.incrementAndGet() == 1 ? null : acknowledgement(result));
            assertThat(capture.messages(Level.ERROR)).singleElement().asString()
                    .contains("phase=ACK_PLAN", "Provider Callback Acknowledgement is missing");
            assertThat(capture.messages()).contains("logSave=NOT_ATTEMPTED", "ackResult=PROCESSING_FAILED");
        }
        org.mockito.Mockito.verifyNoInteractions(logs);
    }

    private ProviderCallbackExecutor executor(
            ProviderCallbackLogService callbackLogService,
            CallbackResponseWriter responseWriter) {
        return new ProviderCallbackExecutor(
                new ObjectMapper(),
                callbackLogService,
                responseWriter,
                Clock.fixed(RECEIVED_AT, ZoneOffset.UTC));
    }

    private MockHttpServletRequest formRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContentType("application/x-www-form-urlencoded");
        request.addParameter("orderNo", TRANSACTION_NO);
        request.addParameter("sign", "sensitive-signature");
        return request;
    }

    private static ProviderCallbackExecutor.Acknowledgement acknowledgement(
            ProviderCallbackLogResult result) {
        return switch (result) {
            case APPLIED, RECORDED, DUPLICATE ->
                    new ProviderCallbackExecutor.Acknowledgement(
                            200, "success");
            case INVALID -> new ProviderCallbackExecutor.Acknowledgement(
                    400, "failure");
            case CONFLICT ->
                    new ProviderCallbackExecutor.Acknowledgement(
                            409, "failure");
            case PROCESSING_FAILED ->
                    new ProviderCallbackExecutor.Acknowledgement(
                            500, "failure");
        };
    }

    private static PaymentSubTransactionResult applied() {
        return new PaymentSubTransactionResult(
                PaymentSubTransactionStatus.APPLIED, 88L);
    }
}
