package com.gnilc.fission.payment.strategy.callback;

import com.fasterxml.jackson.databind.ObjectMapper;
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
