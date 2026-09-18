package com.gnilc.fission.payment.strategy.provider.mchmd5;

import java.time.Duration;
import com.gnilc.fission.payment.strategy.exception.PaymentOrderQueryRateLimitedException;
import com.gnilc.fission.payment.http.PaymentProviderTransportException;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.ParameterizedTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackContext;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryResult;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderStatus;
import com.gnilc.fission.payment.strategy.callback.CallbackResponseWriter;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryResult;
import com.gnilc.fission.payment.strategy.initiation.PaymentInitiationRecorder;
import com.gnilc.fission.payment.strategy.query.PaymentOrderQueryRateLimiter;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.query.QueryRateLimitDecision;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackExecutor;
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import com.gnilc.fission.payment.strategy.transfer.TransferChannelConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryResult;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderStatus;
import com.gnilc.fission.payment.strategy.transfer.TransferRecipient;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationNotSentException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import com.gnilc.fission.payment.strategy.exception.UnsupportedPaymentQueryException;
import org.junit.jupiter.api.BeforeEach;
import ch.qos.logback.classic.Level;
import com.gnilc.fission.payment.PaymentLogCapture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 验证共享 MCH-MD5 模板的审计、验签、绑定、限频与扩展点后置条件。 */
class AbstractMchMd5PaymentChannelStrategyTest {
    private static final Instant INITIATED_AT =
            Instant.parse("2026-08-18T01:02:03Z");
    private static final String TRANSACTION_NO =
            "PT20260818010203000000000";
    private static final String SECRET = "secret";

    private final PaymentProviderHttpClient httpClient =
            mock(PaymentProviderHttpClient.class);
    private final PaymentInitiationRecorder initiationRecorder =
            mock(PaymentInitiationRecorder.class);
    private final PaymentOrderQueryRateLimiter orderQueryRateLimiter =
            mock(PaymentOrderQueryRateLimiter.class);
    private final PaymentSubTransactionApplication subTransactions =
            mock(PaymentSubTransactionApplication.class);
    private final ProviderCallbackLogService callbackLogService =
            mock(ProviderCallbackLogService.class);
    private final MchMd5Signer signer = new MchMd5Signer();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private TestStrategy strategy;

    private PaymentLogCapture logs;

    @AfterEach
    void restoreLogs() {
        logs.close();
    }

    @BeforeEach
    void setUp() {
        logs = new PaymentLogCapture(Level.INFO);
        when(orderQueryRateLimiter.acquire(any()))
                .thenReturn(QueryRateLimitDecision.allowed());
        when(callbackLogService.appendIndependent(any())).thenReturn(true);
        strategy = new TestStrategy(
                new ProviderInitiationExchange(
                        httpClient, initiationRecorder),
                httpClient,
                orderQueryRateLimiter,
                signer,
                objectMapper,
                subTransactions,
                callbackExecutor(),
                Clock.fixed(INITIATED_AT, ZoneOffset.UTC));
    }

    @Test
    void decimalTransferAmountFailsBeforeProviderIoForEveryMchMd5Channel() {
        assertThatThrownBy(() -> strategy.initiateTransfer(
                transferRequest(new BigDecimal("10.50"))))
                .isInstanceOf(PaymentInitiationNotSentException.class);

        verifyNoInteractions(httpClient, initiationRecorder);
        assertThat(logs.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                .contains("outcome=NOT_SENT", TRANSACTION_NO));
        assertThat(logs.messages()).doesNotContain("event=payment.http.started");

    }

    @Test
    void invalidSignatureReportsItsPhaseWithoutDebugLogging() throws Exception {
        Map<String, String> fields = signedTransferResponse("4");
        fields.put("sign", "invalid-signature");
        when(httpClient.postForm(any(), any())).thenReturn(response(fields));

        assertThatThrownBy(() -> strategy.initiateTransfer(transferRequest(BigDecimal.TEN)))
                .isInstanceOf(PaymentInitiationUncertainException.class);

        assertThat(logs.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                .contains("phase=RESPONSE_VERIFY", "SIGNATURE_INVALID", TRANSACTION_NO));
        assertThat(logs.messages()).doesNotContain("invalid-signature");
    }

    @Test
    void integerTransferAmountReachesProviderAsAnInteger() throws Exception {
        when(httpClient.postForm(any(), any())).thenReturn(response(
                signedTransferResponse("4")));

        strategy.initiateTransfer(transferRequest(new BigDecimal("10.00")));

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(httpClient).postForm(any(), body.capture());
        assertThat(decodeForm(body.getValue()))
                .containsEntry("transfer_amount", "10")
                .containsEntry("sign_type", "MD5");
    }

    @Test
    void transferRespCodeFailureIsUncertain() throws Exception {
        when(httpClient.postForm(any(), any())).thenReturn(response(Map.of(
                "respCode", "FAIL",
                "errorMsg", "Provider result is pending")));

        assertThatThrownBy(() -> strategy.initiateTransfer(
                transferRequest(BigDecimal.TEN)))
                .isInstanceOf(PaymentInitiationUncertainException.class);
        assertThat(logs.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                .contains("providerCode=FAIL", "providerReason=Provider result is pending", "outcome=UNCERTAIN"));

    }

    @Test
    void verifiedTransferFailureIsRejected() throws Exception {
        Map<String, String> fields = signedTransferResponse("2");
        fields.put("errorMsg", "Insufficient balance accountName=\"Private Customer\"");
        fields.remove("sign");
        fields.put("sign", signer.sign(fields, SECRET));
        when(httpClient.postForm(any(), any())).thenReturn(response(fields));

        assertThatThrownBy(() -> strategy.initiateTransfer(
                transferRequest(BigDecimal.TEN)))
                .isInstanceOf(PaymentInitiationRejectedException.class);
        assertThat(logs.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                .contains("outcome=REJECTED", "providerCode=SUCCESS", "tradeResult=2",
                        "providerReason=Insufficient balance", TRANSACTION_NO));
        assertThat(logs.messages()).doesNotContain("Private Customer");

    }

    @Test
    void verifiedTransferProcessingReturnsProviderTransactionNumber()
            throws Exception {
        when(httpClient.postForm(any(), any())).thenReturn(response(
                signedTransferResponse("4")));

        TransferInitiationResult result = strategy.initiateTransfer(
                transferRequest(BigDecimal.TEN));

        assertThat(result.getProviderTransactionNo()).isEqualTo("provider-1");
    }

    @Test
    void collectionOrderQueryMapsVerifiedProviderFact() throws Exception {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("respCode", "SUCCESS");
        fields.put("tradeMsg", "success");
        fields.put("tradeResult", "0");
        fields.put("mchId", "merchant-1");
        fields.put("mchOrderNo", TRANSACTION_NO);
        fields.put("oriAmount", "10.00");
        fields.put("tradeAmount", "0.00");
        fields.put("orderDate", "2026-08-18 01:02:03");
        fields.put("orderNo", "provider-1");
        fields.put("signType", "MD5");
        fields.put("sign", signer.sign(fields, SECRET));
        when(httpClient.postForm(any(), any())).thenReturn(response(fields));

        CollectionOrderQueryResult result = strategy.queryCollectionOrder(
                collectionOrderQueryRequest());

        assertThat(result.getStatus()).isEqualTo(CollectionOrderStatus.UNPAID);
        assertThat(result.getPaidAmount()).isEqualByComparingTo("0.00");
        verify(orderQueryRateLimiter).acquire(TRANSACTION_NO);
    }

    @Test
    void collectionOrderQueryWithoutCapabilityStopsBeforeRateLimitAndIo() {
        assertThatThrownBy(() -> strategy.queryCollectionOrder(
                new CollectionOrderQueryRequest(
                        null,
                        TRANSACTION_NO,
                        BigDecimal.TEN,
                        INITIATED_AT,
                        null)))
                .isInstanceOf(UnsupportedPaymentQueryException.class);

        verifyNoInteractions(orderQueryRateLimiter, httpClient);
    }

    @Test
    void invalidCallbackSignatureDoesNotReachPaymentApplication()
            throws Exception {
        Map<String, String> fields = signedCollectionCallback();
        fields.put("sign", "invalid-signature");

        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            strategy.handleCollectionCallback(
                    collectionCallbackContext(),
                    formRequest(fields),
                    new MockHttpServletResponse());
            assertThat(capture.messages()).contains("phase=SIGNATURE_VERIFY", "transactionNo=")
                    .doesNotContain(fields.get("sign"), SECRET);
        }

        verify(subTransactions, never()).apply(any());
    }

    /** 扩展点只有在真实验签后才能接管；接管后仍须提供完整收尾计划，不能绕过可信输入前提。 */
    @Test
    void verifiedCallbackHookCanTakeOverBeforeBindingAndProcessing()
            throws Exception {
        TakeoverStrategy takeover = new TakeoverStrategy(
                new ProviderInitiationExchange(
                        httpClient, initiationRecorder),
                httpClient,
                orderQueryRateLimiter,
                signer,
                objectMapper,
                subTransactions,
                callbackExecutor(),
                Clock.fixed(INITIATED_AT, ZoneOffset.UTC));
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("signType", "MD5");
        fields.put("sign", signer.sign(fields, SECRET));
        MockHttpServletResponse response = new MockHttpServletResponse();

        takeover.handleCollectionCallback(
                new CollectionCallbackContext(
                        77L,
                        new CollectionCallbackConfig("merchant-1", SECRET),
                        TRANSACTION_NO,
                        BigDecimal.TEN,
                        null),
                formRequest(fields),
                response);

        verifyNoInteractions(subTransactions);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).isEqualTo("success");
        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getResult())
                .isEqualTo(ProviderCallbackLogResult.DUPLICATE);
        assertThat(log.getValue().getMessage()).isEqualTo("TAKEN_OVER");
    }

    @ParameterizedTest
    @ValueSource(strings = {"2", "3", "4"})
    void transferOrderQueryUsesTheDocumentedMchTransferIdField(String tradeResult)
            throws Exception {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("respCode", "SUCCESS");
        fields.put("mchId", "merchant-1");
        fields.put("mchTransferId", TRANSACTION_NO);
        fields.put("transferAmount", "10");
        fields.put("applyDate", "2026-08-18 01:02:03");
        fields.put("tradeNo", "provider-1");
        fields.put("tradeResult", tradeResult);
        fields.put("signType", "MD5");
        fields.put("sign", signer.sign(fields, "secret"));
        when(httpClient.postForm(any(), any())).thenReturn(response(fields));

        TransferOrderQueryResult result = strategy.queryTransferOrder(
                new TransferOrderQueryRequest(
                        new PaymentQueryConfig(
                                "merchant-1",
                                "520",
                                URI.create(
                                        "https://query.example.test/custom-transfer-status"),
                                "secret"),
                        TRANSACTION_NO,
                        new BigDecimal("10.00"),
                        INITIATED_AT,
                        "provider-1"));

        TransferOrderStatus expected = switch (tradeResult) {
            case "2" -> TransferOrderStatus.FAILED;
            case "3" -> TransferOrderStatus.REJECTED;
            default -> TransferOrderStatus.PROCESSING;
        };
        assertThat(result.getStatus()).isEqualTo(expected);
        assertThat(logs.messages(Level.INFO)).anySatisfy(message -> assertThat(message)
                .contains("queryResult=SUCCEEDED", "paymentStatus=" + expected));
        assertThat(logs.messages(Level.WARN)).isEmpty();
        assertThat(logs.messages(Level.ERROR)).isEmpty();
        org.mockito.InOrder order = org.mockito.Mockito.inOrder(orderQueryRateLimiter, httpClient);
        order.verify(orderQueryRateLimiter).acquire(TRANSACTION_NO);
        order.verify(httpClient).postForm(any(), any());
        verifyNoInteractions(initiationRecorder, subTransactions);
        verify(httpClient).postForm(
                eq(URI.create(
                        "https://query.example.test/custom-transfer-status")),
                any());
    }

    @Test
    void transferOrderQueryWithoutCapabilityIsUnsupportedBeforeRateLimitAndIo() {
        assertThatThrownBy(() -> strategy.queryTransferOrder(
                new TransferOrderQueryRequest(
                        null,
                        TRANSACTION_NO,
                        BigDecimal.TEN,
                        INITIATED_AT,
                        null)))
                .isInstanceOf(UnsupportedPaymentQueryException.class);

        verifyNoInteractions(orderQueryRateLimiter, httpClient);
        assertThat(logs.messages()).contains("queryResult=UNSUPPORTED").doesNotContain("stack=");
        assertThat(logs.messages(Level.WARN)).isEmpty();
        assertThat(logs.messages(Level.ERROR)).isEmpty();
    }

    @Test
    void mchBalanceQueryReturnsVerifiedAmountsWithoutOrderRateLimit()
            throws Exception {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("respCode", "SUCCESS");
        fields.put("mchId", "merchant-1");
        fields.put("amount", "200");
        fields.put("frozenAmount", "50");
        fields.put("availableAmount", "150");
        fields.put("signType", "MD5");
        fields.put("sign", signer.sign(fields, "secret"));
        when(httpClient.postForm(any(), any())).thenReturn(response(fields));

        MchBalanceQueryResult result = strategy.queryMchBalance(
                new MchBalanceQueryRequest(99L, new PaymentQueryConfig(
                        "merchant-1",
                        "520",
                        URI.create(
                                "https://query.example.test/custom-balance"),
                        "secret")));

        assertThat(result.getAvailableAmount()).isEqualByComparingTo("150");
        verify(httpClient).postForm(
                eq(URI.create("https://query.example.test/custom-balance")),
                any());
        verifyNoInteractions(orderQueryRateLimiter);
        assertThat(logs.messages()).contains("queryType=MCH_BALANCE", "paymentChannelId=99")
                .contains("bodyBytes=", "bodySha256=", "queryResult=SUCCEEDED");
    }

    @Test
    void mchBalanceQueryWithoutCapabilityIsUnsupportedBeforeIo() {
        assertThatThrownBy(() -> strategy.queryMchBalance(
                new MchBalanceQueryRequest(null)))
                .isInstanceOf(UnsupportedPaymentQueryException.class);

        verifyNoInteractions(httpClient, orderQueryRateLimiter);
    }

    @Test
    void missingTransferRequestRetainsThePreciseAdapterCause() {
        assertThatThrownBy(() -> strategy.initiateTransfer(null))
                .isInstanceOf(PaymentInitiationNotSentException.class)
                .hasMessage("INITIATION_REQUEST_INVALID")
                .cause()
                .hasMessage("MchMd5 Transfer request is missing");

        verifyNoInteractions(httpClient, initiationRecorder);
    }

    @Test
    void queryRejectsFailedHttpStatus() throws Exception {
        ProviderHttpResponse failedStatus = ProviderHttpResponse.fromBytes(
                503,
                "unavailable".getBytes(StandardCharsets.UTF_8),
                "text/plain");
        when(httpClient.postForm(any(), any())).thenReturn(failedStatus);

        assertThatThrownBy(() -> strategy.queryTransferOrder(validTransferQuery()))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage("MchMd5 Provider HTTP status is not successful: 503");
    }

    @Test
    void queryRejectsMismatchedAmount() throws Exception {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("respCode", "SUCCESS");
        fields.put("mchId", "merchant-1");
        fields.put("mchTransferId", TRANSACTION_NO);
        fields.put("transferAmount", "11");
        fields.put("applyDate", "2026-08-18 01:02:03");
        fields.put("tradeNo", "provider-1");
        fields.put("tradeResult", "4");
        fields.put("signType", "MD5");
        fields.put("sign", signer.sign(fields, "secret"));
        when(httpClient.postForm(any(), any())).thenReturn(response(fields));

        assertThatThrownBy(() -> strategy.queryTransferOrder(
                validTransferQuery()))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage(
                        "MchMd5 Provider Amount does not match expected Amount for field transferAmount");
    }

    @ParameterizedTest
    @ValueSource(strings = {"HTTP_STATUS", "PROVIDER_RESULT", "RESPONSE_VERIFY", "RESPONSE_BIND", "RATE_LIMIT", "HTTP_EXCHANGE"})
    void queryDiagnosticsIdentifyFailurePhaseWithoutRawPayload(String phase) throws Exception {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("respCode", phase.equals("PROVIDER_RESULT") ? "DECLINED" : "SUCCESS");
        fields.put("errorMsg", "Provider denied secret=private-key");
        fields.put("mchId", "merchant-1");
        fields.put("mchTransferId", TRANSACTION_NO);
        fields.put("transferAmount", phase.equals("RESPONSE_BIND") ? "11" : "10");
        fields.put("applyDate", "2026-08-18 01:02:03");
        fields.put("tradeNo", "provider-1");
        fields.put("tradeResult", "4");
        fields.put("signType", "MD5");
        fields.put("sign", signer.sign(fields, "secret"));
        if (phase.equals("RESPONSE_VERIFY")) fields.put("sign", "private-signature");
        ProviderHttpResponse response = phase.equals("HTTP_STATUS")
                ? ProviderHttpResponse.fromBytes(503, "secret=private-body".getBytes(StandardCharsets.UTF_8), "text/plain")
                : response(fields);
        when(httpClient.postForm(any(), any())).thenReturn(response);
        IllegalStateException redisFailure = new IllegalStateException("Redis unavailable secret=private-key");
        if (phase.equals("RATE_LIMIT")) when(orderQueryRateLimiter.acquire(any())).thenThrow(redisFailure);
        if (phase.equals("HTTP_EXCHANGE")) when(httpClient.postForm(any(), any()))
                .thenThrow(new PaymentProviderTransportException("connection timed out secret=private-key"));
        assertThatThrownBy(() -> strategy.queryTransferOrder(validTransferQuery()))
                .isInstanceOf(phase.equals("RATE_LIMIT") ? IllegalStateException.class : PaymentQueryExecutionException.class);
        Level level = phase.equals("RATE_LIMIT") || phase.equals("HTTP_EXCHANGE") ? Level.ERROR : Level.WARN;
        assertThat(logs.messages(level)).anySatisfy(message -> assertThat(message)
                .contains("event=payment.query.failed", "phase=" + phase, "transactionNo=" + TRANSACTION_NO));
        assertThat(logs.messages()).doesNotContain("private-key", "private-signature", "private-body", fields.get("sign"));
        if (phase.equals("PROVIDER_RESULT")) assertThat(logs.messages()).contains(
                "responseVerified=false", "providerCode=DECLINED", "providerReason=Provider denied");
        if (phase.equals("HTTP_STATUS")) assertThat(logs.messages()).contains("httpStatus=503", "not successful: 503");
        if (phase.equals("RATE_LIMIT")) verifyNoInteractions(httpClient);
        verifyNoInteractions(initiationRecorder, subTransactions);
    }

    @Test
    void orderRateLimitIsAnInfoOutcomeWithoutHttpOrStacks() {
        when(orderQueryRateLimiter.acquire(TRANSACTION_NO)).thenReturn(QueryRateLimitDecision.denied(Duration.ofMillis(1201)));
        assertThatThrownBy(() -> strategy.queryTransferOrder(validTransferQuery()))
                .isInstanceOf(PaymentOrderQueryRateLimitedException.class);
        assertThat(logs.messages()).contains("queryResult=RATE_LIMITED", "retryAfterMs=1201").doesNotContain("stack=");
        assertThat(logs.messages(Level.WARN)).isEmpty();
        assertThat(logs.messages(Level.ERROR)).isEmpty();
        verifyNoInteractions(httpClient);
    }

    private CollectionOrderQueryRequest collectionOrderQueryRequest() {
        return new CollectionOrderQueryRequest(
                new PaymentQueryConfig(
                        "merchant-1",
                        "520",
                        URI.create(
                                "https://query.example.test/custom-collection-status"),
                        SECRET),
                TRANSACTION_NO,
                BigDecimal.TEN,
                INITIATED_AT,
                "provider-1");
    }

    private CollectionCallbackContext collectionCallbackContext() {
        return new CollectionCallbackContext(
                77L,
                new CollectionCallbackConfig("merchant-1", SECRET),
                TRANSACTION_NO,
                BigDecimal.TEN,
                "provider-1");
    }

    private Map<String, String> signedCollectionCallback() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("tradeResult", "1");
        fields.put("oriAmount", "10.00");
        fields.put("amount", "10.00");
        fields.put("mchId", "merchant-1");
        fields.put("orderNo", "provider-1");
        fields.put("mchOrderNo", TRANSACTION_NO);
        fields.put("orderDate", "2026-08-18 01:02:03");
        fields.put("signType", "MD5");
        fields.put("sign", signer.sign(fields, SECRET));
        return fields;
    }

    private Map<String, String> signedTransferResponse(String tradeResult) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("signType", "MD5");
        fields.put("respCode", "SUCCESS");
        fields.put("errorMsg", null);
        fields.put("mchId", "merchant-1");
        fields.put("merTransferId", TRANSACTION_NO);
        fields.put("transferAmount", "10.00");
        fields.put("applyDate", "2026-08-18 01:02:03");
        fields.put("tradeNo", "provider-1");
        fields.put("tradeResult", tradeResult);
        fields.put("sign", signer.sign(fields, SECRET));
        return fields;
    }

    private MockHttpServletRequest formRequest(Map<String, String> fields) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContentType("application/x-www-form-urlencoded");
        fields.forEach(request::addParameter);
        return request;
    }

    private ProviderCallbackExecutor callbackExecutor() {
        return new ProviderCallbackExecutor(
                objectMapper,
                callbackLogService,
                new CallbackResponseWriter(),
                Clock.fixed(INITIATED_AT, ZoneOffset.UTC));
    }

    private TransferOrderQueryRequest validTransferQuery() {
        return new TransferOrderQueryRequest(
                transferQueryConfig("merchant-1", "secret"),
                TRANSACTION_NO,
                BigDecimal.TEN,
                INITIATED_AT,
                null);
    }

    private PaymentQueryConfig transferQueryConfig(
            String mchId,
            String secret) {
        return new PaymentQueryConfig(
                mchId,
                "520",
                URI.create(
                        "https://query.example.test/custom-transfer-status"),
                secret);
    }

    private TransferInitiationRequest transferRequest(BigDecimal amount) {
        return new TransferInitiationRequest(
                transferConfig(),
                TRANSACTION_NO,
                amount,
                INITIATED_AT,
                URI.create("https://merchant.test/callback"),
                "Withdrawal " + TRANSACTION_NO,
                new TransferRecipient(
                        "NGR044", "Synthetic Recipient", "0000000000"));
    }

    private TransferChannelConfig transferConfig() {
        return new TransferChannelConfig(
                "merchant-1",
                "520",
                URI.create("https://provider.test/pay/transfer"),
                "secret");
    }

    private ProviderHttpResponse response(Map<String, String> fields)
            throws Exception {
        return ProviderHttpResponse.fromBytes(
                200,
                objectMapper.writeValueAsBytes(fields),
                "application/json");
    }

    private Map<String, String> decodeForm(String body) {
        Map<String, String> result = new LinkedHashMap<>();
        for (String pair : body.split("&")) {
            int separator = pair.indexOf('=');
            result.put(
                    URLDecoder.decode(
                            pair.substring(0, separator), StandardCharsets.UTF_8),
                    URLDecoder.decode(
                            pair.substring(separator + 1),
                            StandardCharsets.UTF_8));
        }
        return result;
    }

    private static class TestStrategy
            extends AbstractMchMd5PaymentChannelStrategy {
        protected TestStrategy(
                ProviderInitiationExchange initiationExchange,
                PaymentProviderHttpClient httpClient,
                PaymentOrderQueryRateLimiter orderQueryRateLimiter,
                MchMd5Signer signer,
                ObjectMapper objectMapper,
                PaymentSubTransactionApplication subTransactions,
                ProviderCallbackExecutor callbackExecutor,
                Clock clock) {
            super(
                    initiationExchange,
                    httpClient,
                    orderQueryRateLimiter,
                    signer,
                    objectMapper,
                    subTransactions,
                    callbackExecutor,
                    clock);
        }

        @Override
        public PaymentProvider provider() {
            return PaymentProvider.WATCHPAY;
        }

        @Override
        public CollectionOrderQueryResult queryCollectionOrder(
                CollectionOrderQueryRequest request)
                throws PaymentQueryException {
            return executeCollectionOrderQuery(request);
        }
    }

    private static final class TakeoverStrategy extends TestStrategy {
        private TakeoverStrategy(
                ProviderInitiationExchange initiationExchange,
                PaymentProviderHttpClient httpClient,
                PaymentOrderQueryRateLimiter orderQueryRateLimiter,
                MchMd5Signer signer,
                ObjectMapper objectMapper,
                PaymentSubTransactionApplication subTransactions,
                ProviderCallbackExecutor callbackExecutor,
                Clock clock) {
            super(
                    initiationExchange,
                    httpClient,
                    orderQueryRateLimiter,
                    signer,
                    objectMapper,
                    subTransactions,
                    callbackExecutor,
                    clock);
        }

        @Override
        protected void afterCallbackVerified(CallbackContext context) {
            context.setCompletion(new CallbackCompletion(
                    ProviderCallbackLogResult.DUPLICATE,
                    "TAKEN_OVER"));
            context.setHandled(true);
        }
    }
}
