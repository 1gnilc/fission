package com.gnilc.fission.payment.strategy.provider.shpay;

import java.time.Duration;
import com.gnilc.fission.payment.strategy.exception.PaymentOrderQueryRateLimitedException;
import com.gnilc.fission.payment.http.PaymentProviderTransportException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.payment.strategy.callback.CallbackResponseWriter;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackContext;
import com.gnilc.fission.payment.strategy.collection.CollectionChannelConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationResult;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderStatus;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.initiation.PaymentInitiationRecorder;
import com.gnilc.fission.payment.strategy.query.PaymentOrderQueryRateLimiter;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackExecutor;
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import com.gnilc.fission.payment.strategy.query.QueryRateLimitDecision;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackContext;
import com.gnilc.fission.payment.strategy.transfer.TransferChannelConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferRecipient;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationNotSentException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import org.junit.jupiter.api.BeforeEach;
import ch.qos.logback.classic.Level;
import com.gnilc.fission.payment.PaymentLogCapture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 验证 SHPay 发起、查询与回调各自的绑定和签名契约，以及 reference 对多笔付款的身份作用。 */
class ShPayPaymentChannelStrategyTest {
    private static final String TRANSACTION_NO =
            "PT20260826010203000000000";
    private static final String SECRET = "shpay-secret";
    private static final Instant NOW = Instant.parse("2026-08-26T01:02:03Z");

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PaymentProviderHttpClient httpClient =
            mock(PaymentProviderHttpClient.class);
    private final PaymentOrderQueryRateLimiter rateLimiter =
            mock(PaymentOrderQueryRateLimiter.class);
    private final PaymentSubTransactionApplication subTransactions =
            mock(PaymentSubTransactionApplication.class);
    private final ProviderCallbackLogService callbackLogs =
            mock(ProviderCallbackLogService.class);
    private final ShPaySigner signer = new ShPaySigner();
    private ShPayPaymentChannelStrategy strategy;

    private PaymentLogCapture logs;

    @AfterEach
    void restoreLogs() {
        logs.close();
    }

    @BeforeEach
    void setUp() {
        logs = new PaymentLogCapture(Level.INFO);
        when(rateLimiter.acquire(any())).thenReturn(
                QueryRateLimitDecision.allowed());
        when(callbackLogs.appendIndependent(any())).thenReturn(true);
        strategy = new ShPayPaymentChannelStrategy(
                new ProviderInitiationExchange(
                        httpClient, mock(PaymentInitiationRecorder.class)),
                httpClient,
                rateLimiter,
                signer,
                objectMapper,
                subTransactions,
                new ProviderCallbackExecutor(
                        objectMapper,
                        callbackLogs,
                        new CallbackResponseWriter(),
                        Clock.fixed(NOW, ZoneOffset.UTC)),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void collectionInitiationUsesConfiguredMerchantAndAppWithConstants()
            throws Exception {
        logs.close();
        logs = new PaymentLogCapture(Level.DEBUG);
        when(httpClient.postJson(any(), any())).thenReturn(response("""
                {
                  "success": true,
                  "result": {
                    "transNo": "SHPAY-ORDER-1",
                    "outTradeNo": "%s",
                    "link": "https://cashier.example.test/session"
                  }
                }
                """.formatted(TRANSACTION_NO)));

        CollectionInitiationResult result = strategy.initiateCollection(
                collectionRequest());

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(httpClient).postJson(any(), body.capture());
        Map<String, Object> fields = objectMapper.readValue(
                body.getValue(), new TypeReference<>() {
                });
        assertThat(fields)
                .containsEntry("mchtId", 6292584686667904L)
                .containsEntry("appId", 6293704266165152L)
                .containsEntry("countryCode", "NG")
                .containsEntry("email", "quality888@gmail.com")
                .containsEntry("outTradeNo", TRANSACTION_NO)
                .containsEntry("transAmt", "100.12");
        Map<String, String> signedFields = new LinkedHashMap<>();
        fields.forEach((name, value) -> signedFields.put(name, value.toString()));
        assertThat(signer.verify(
                signedFields,
                SECRET,
                signedFields.get("sign"))).isTrue();
        assertThat(result.getProviderTransactionNo()).isEqualTo("SHPAY-ORDER-1");
        assertThat(logs.messages(Level.INFO)).anySatisfy(message -> assertThat(message)
                .contains("provider=SHPAY", "operation=COLLECTION", "outcome=ACCEPTED", "elapsedMs="));
        assertThat(logs.messages()).doesNotContain(SECRET, "quality888@gmail.com", "RESPONSE_VERIFY");

    }

    @Test
    void collectionInitiationMapsAnExplicitProviderRejection() throws Exception {
        when(httpClient.postJson(any(), any())).thenReturn(response("""
                {
                  "success": false,
                  "code": "INVALID_AMOUNT",
                  "message": "Amount rejected"
                }
                """));

        assertThatThrownBy(() -> strategy.initiateCollection(
                collectionRequest()))
                .hasMessage("PROVIDER_REJECTED")
                .isInstanceOfSatisfying(
                        PaymentInitiationRejectedException.class,
                        exception -> assertThat(
                                exception.getSanitizedProviderReason())
                                .isEqualTo("Amount rejected"));
        assertThat(logs.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                .contains("event=payment.provider.rejected", "phase=PROVIDER_RESULT",
                        "providerCode=INVALID_AMOUNT", "providerReason=Amount rejected", TRANSACTION_NO));
        assertThat(logs.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                .contains("outcome=REJECTED", "providerReason=Amount rejected"));
        assertThat(logs.messages(Level.DEBUG)).isEmpty();

    }

    @Test
    void collectionInitiationKeepsAMalformedResponseUncertain() throws Exception {
        when(httpClient.postJson(any(), any())).thenReturn(response("{}"));

        assertThatThrownBy(() -> strategy.initiateCollection(
                collectionRequest()))
                .isInstanceOf(PaymentInitiationUncertainException.class)
                .hasMessage("SHPAY_COLLECTION_RESPONSE_INVALID");
        assertThat(logs.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                .contains("phase=RESPONSE_PARSE", "outcome=UNCERTAIN",
                        "SHPay Provider response Success flag is missing or invalid", TRANSACTION_NO));

    }

    @Test
    void parseFailureLogsLocationWithoutEchoingProviderPayload() throws Exception {
        when(httpClient.postJson(any(), any())).thenReturn(response(
                "{\"result\": privateResponseToken}"));

        assertThatThrownBy(() -> strategy.initiateCollection(collectionRequest()))
                .isInstanceOf(PaymentInitiationUncertainException.class);

        assertThat(logs.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                .contains("phase=RESPONSE_PARSE", "JsonParseException", "line 1", "column"));
        assertThat(logs.messages()).doesNotContain("privateResponseToken");
    }

    @Test
    void transferInitiationUsesTheAppIdentityAndWholeUnitAmount()
            throws Exception {
        when(httpClient.postJson(any(), any())).thenReturn(response("""
                {
                  "success": true,
                  "result": {
                    "transNo": "SHPAY-TRANSFER-1",
                    "outTradeNo": "%s"
                  }
                }
                """.formatted(TRANSACTION_NO)));

        TransferInitiationResult result = strategy.initiateTransfer(
                new TransferInitiationRequest(
                        new TransferChannelConfig(
                                "6292584686667904",
                                "6293704266165152",
                                null,
                                URI.create(
                                        "https://provider.example.test/pay-out"),
                                SECRET),
                        TRANSACTION_NO,
                        new BigDecimal("100.000000"),
                        NOW,
                        URI.create("https://api.example.test/callback"),
                        "Withdrawal " + TRANSACTION_NO,
                        new TransferRecipient(
                                "090158", "Test Customer", "7030221")));

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(httpClient).postJson(any(), body.capture());
        Map<String, Object> fields = objectMapper.readValue(
                body.getValue(), new TypeReference<>() {
                });
        assertThat(fields)
                .containsEntry("mchtId", 6292584686667904L)
                .containsEntry("appId", 6293704266165152L)
                .containsEntry("countryCode", "NG")
                .containsEntry("transAmt", "100")
                .containsEntry("accountName", "Test Customer")
                .containsEntry("accountNo", "7030221")
                .containsEntry("bankCode", "090158")
                .doesNotContainKey("email");
        Map<String, String> signedFields = new LinkedHashMap<>();
        fields.forEach((name, value) -> signedFields.put(name, value.toString()));
        assertThat(signer.verify(
                signedFields,
                SECRET,
                signedFields.get("sign"))).isTrue();
        assertThat(result.getProviderTransactionNo())
                .isEqualTo("SHPAY-TRANSFER-1");
    }

    @Test
    void collectionQueryReturnsTheProviderActualAmount() throws Exception {
        when(httpClient.get(any())).thenReturn(response("""
                {
                  "success": true,
                  "result": {
                    "transNo": "SHPAY-ORDER-1",
                    "outTradeNo": "%s",
                    "transStatus": "SUCCESS",
                    "transAmt": "40.1234"
                  }
                }
                """.formatted(TRANSACTION_NO)));

        var result = strategy.queryCollectionOrder(
                new CollectionOrderQueryRequest(
                        queryConfig("pay-query"),
                        TRANSACTION_NO,
                        new BigDecimal("100.120000"),
                        NOW,
                        "SHPAY-ORDER-1"));

        assertThat(result.getStatus())
                .isEqualTo(CollectionOrderStatus.SUCCEEDED);
        assertThat(result.getProviderTransactionNo())
                .isEqualTo("SHPAY-ORDER-1");
        assertThat(result.getPaidAmount())
                .isEqualByComparingTo("40.123400");
        ArgumentCaptor<URI> endpoint = ArgumentCaptor.forClass(URI.class);
        verify(httpClient).get(endpoint.capture());
        assertThat(endpoint.getValue().getRawQuery())
                .contains("mchtId=6292584686667904")
                .contains("appId=6293704266165152")
                .contains("outTradeNo=" + TRANSACTION_NO)
                .contains("sign=");
    }

    @Test
    void collectionQueryDoesNotConcealRateLimiterInfrastructureFailure() {
        when(rateLimiter.acquire(TRANSACTION_NO)).thenThrow(
                new IllegalStateException("Redis unavailable"));

        assertThatThrownBy(() -> strategy.queryCollectionOrder(
                new CollectionOrderQueryRequest(
                        queryConfig("pay-query"),
                        TRANSACTION_NO,
                        new BigDecimal("100.120000"),
                        NOW,
                        "SHPAY-ORDER-1")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Redis unavailable");
    }

    @Test
    void balanceQueryReturnsSixDigitAvailableAmount() throws Exception {
        when(httpClient.get(any())).thenReturn(response("""
                {
                  "success": true,
                  "result": {
                    "appId": 6293704266165152,
                    "availableAmt": "1500.123456",
                    "currency": "NGN"
                  }
                }
                """));

        var result = strategy.queryMchBalance(
                new MchBalanceQueryRequest(99L, queryConfig("balance")));

        assertThat(result.getAvailableAmount())
                .isEqualByComparingTo("1500.123456");
        assertThat(logs.messages()).contains("paymentChannelId=99", "queryType=MCH_BALANCE", "queryResult=SUCCEEDED")
                .doesNotContain(SECRET, "mchtId=", "sign=");
    }

    @Test
    void initialCollectionAcceptsTheDocumentedCallbackSignatureAndUsesReference()
            throws Exception {
        when(subTransactions.apply(any())).thenReturn(applied());
        Map<String, String> fields = callbackFields();
        fields.put("transAmt", "40.1234");
        signCallback(fields);
        MockHttpServletResponse response = new MockHttpServletResponse();

        try (PaymentLogCapture capture = new PaymentLogCapture(Level.DEBUG)) {
            strategy.handleCollectionCallback(
                    callbackContext(), jsonRequest(fields), response);
            assertThat(capture.messages()).contains("phase=FIELD_BINDING", "transactionNo=")
                    .doesNotContain(fields.get("sign"));
        }

        ArgumentCaptor<VerifiedPaymentSubTransaction> command =
                ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(subTransactions).apply(command.capture());
        assertThat(command.getValue().getPaymentType())
                .isEqualTo(PaymentSubTransactionType.INITIAL);
        assertThat(command.getValue().getPaymentNo()).isEqualTo("PAYMENT-REF-1");
        assertThat(command.getValue().getProviderTransactionNo())
                .isEqualTo("SHPAY-ORDER-1");
        assertThat(command.getValue().getProviderAmount())
                .isEqualByComparingTo("40.123400");
        assertThat(response.getContentAsString()).isEqualTo("SUCCESS");
    }

    @Test
    void callbackRejectsAChangedDocumentedSignedField() throws Exception {
        Map<String, String> fields = callbackFields();
        fields.put("transAmt", "40.1234");
        signCallback(fields);
        fields.put("transAmt", "40.1235");
        MockHttpServletResponse response = new MockHttpServletResponse();

        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            strategy.handleCollectionCallback(
                    callbackContext(), jsonRequest(fields), response);
            assertThat(capture.messages()).contains("phase=SIGNATURE_VERIFY", "transactionNo=")
                    .doesNotContain(fields.get("sign"));
        }

        verify(subTransactions, never()).apply(any());
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).isEqualTo("FAIL");
    }

    @Test
    void repeatCollectionUsesPaymentAmountAndTheSameReferenceRule()
            throws Exception {
        when(subTransactions.apply(any())).thenReturn(applied());
        Map<String, String> fields = callbackFields();
        fields.put("paymentAmount", "60.0001");
        signCallback(fields);

        strategy.handleCollectionCallback(
                callbackContext(),
                jsonRequest(fields),
                new MockHttpServletResponse());

        ArgumentCaptor<VerifiedPaymentSubTransaction> command =
                ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(subTransactions).apply(command.capture());
        assertThat(command.getValue().getPaymentType())
                .isEqualTo(PaymentSubTransactionType.REPEAT);
        assertThat(command.getValue().getPaymentNo()).isEqualTo("PAYMENT-REF-1");
        assertThat(command.getValue().getProviderAmount())
                .isEqualByComparingTo("60.000100");
    }

    @Test
    void actionableCallbackWithoutReferenceIsInvalid() throws Exception {
        Map<String, String> fields = callbackFields();
        fields.remove("reference");
        fields.put("transAmt", "40.00");
        signCallback(fields);
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.handleCollectionCallback(
                callbackContext(), jsonRequest(fields), response);

        verify(subTransactions, never()).apply(any());
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).isEqualTo("FAIL");
    }

    @Test
    void transferUsesReferenceAsItsPaymentNumber() throws Exception {
        when(subTransactions.apply(any())).thenReturn(applied());
        Map<String, String> fields = callbackFields();
        fields.put("event", "PAYOUT");
        fields.put("transAmt", "100");
        signCallback(fields);

        strategy.handleTransferCallback(
                new TransferCallbackContext(
                        78L,
                        new TransferCallbackConfig(
                                "6292584686667904",
                                SECRET),
                        TRANSACTION_NO,
                        new BigDecimal("100.000000"),
                        "SHPAY-ORDER-1"),
                jsonRequest(fields),
                new MockHttpServletResponse());

        ArgumentCaptor<VerifiedPaymentSubTransaction> command =
                ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(subTransactions).apply(command.capture());
        assertThat(command.getValue().getPaymentType()).isNull();
        assertThat(command.getValue().getPaymentNo()).isEqualTo("PAYMENT-REF-1");
        assertThat(command.getValue().getOutcome())
                .isEqualTo(PaymentSubTransactionOutcome.SUCCEEDED);
    }

    @Test
    void rejectsUnrepresentableInitiationAmountsBeforeSendingHttp() {
        CollectionInitiationRequest request = collectionRequest();
        for (String amount : java.util.List.of("100.001", "100000000000000000")) {
            assertThatThrownBy(() -> strategy.initiateCollection(
                    new CollectionInitiationRequest(request.getConfig(), request.getTransactionNo(),
                            new BigDecimal(amount), request.getInitiatedAt(), request.getCallbackUrl(),
                            request.getRedirectUrl(), request.getDescription())))
                    .isInstanceOf(PaymentInitiationNotSentException.class)
                    .hasMessage("SHPAY_COLLECTION_REQUEST_INVALID");
        }
        org.mockito.Mockito.verifyNoInteractions(httpClient);
    }

    @Test
    void initiationRequestStructureRetainsPreciseCauses() {
        assertThatThrownBy(() -> strategy.initiateCollection(null))
                .isInstanceOf(PaymentInitiationNotSentException.class)
                .hasMessage("SHPAY_COLLECTION_REQUEST_INVALID")
                .cause()
                .hasMessage("SHPay Collection request is missing");
        assertThatThrownBy(() -> strategy.initiateCollection(
                new CollectionInitiationRequest(
                        null,
                        TRANSACTION_NO,
                        BigDecimal.TEN,
                        NOW,
                        URI.create("https://api.example.test/callback"),
                        URI.create("https://mobile.example.test/return"),
                        "Deposit " + TRANSACTION_NO)))
                .isInstanceOf(PaymentInitiationNotSentException.class)
                .cause()
                .hasMessage("SHPay Collection config is missing");
        assertThatThrownBy(() -> strategy.initiateTransfer(null))
                .isInstanceOf(PaymentInitiationNotSentException.class)
                .hasMessage("SHPAY_TRANSFER_REQUEST_INVALID")
                .cause()
                .hasMessage("SHPay Transfer request is missing");
    }

    @Test
    void queryConfigDistinguishesEndpointAndSecret() {
        assertThatThrownBy(() -> strategy.queryCollectionOrder(null))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage(
                        "SHPay Collection Order Query request is missing");
        assertThatThrownBy(() -> strategy.queryMchBalance(
                new MchBalanceQueryRequest(null)))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage("SHPay Query config is missing");
        assertThatThrownBy(() -> strategy.queryMchBalance(
                new MchBalanceQueryRequest(new PaymentQueryConfig(
                        "6292584686667904",
                        "6293704266165152",
                        null,
                        null,
                        SECRET))))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage("SHPay Query Endpoint is missing");
        assertThatThrownBy(() -> strategy.queryMchBalance(
                new MchBalanceQueryRequest(new PaymentQueryConfig(
                        "6292584686667904",
                        "6293704266165152",
                        null,
                        URI.create("https://provider.example.test/balance"),
                        null))))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage("SHPay Query Secret is missing");
    }

    @Test
    void queryResponseDistinguishesTransportFactsAndMalformedResult()
            throws Exception {
        ProviderHttpResponse missingBody = ProviderHttpResponse.fromBytes(
                200, null, "application/json");
        ProviderHttpResponse failedStatus = ProviderHttpResponse.fromBytes(
                503,
                "unavailable".getBytes(StandardCharsets.UTF_8),
                "text/plain");
        ProviderHttpResponse missingResult = response("""
                {"success": true}
                """);
        when(httpClient.get(any())).thenReturn(
                null, missingBody, failedStatus, missingResult);

        assertBalanceQueryFailure("SHPay Provider HTTP response is missing");
        assertBalanceQueryFailure(
                "SHPay Provider HTTP response body is missing");
        assertBalanceQueryFailure(
                "SHPay Provider HTTP status is not successful: 503");
        assertBalanceQueryFailure(
                "SHPay Provider response Result is missing");
    }

    @Test
    void transferQueryDistinguishesMissingExpectedAmountFromMismatch()
            throws Exception {
        TransferOrderQueryRequest missingExpected =
                new TransferOrderQueryRequest(
                        queryConfig("transfer-query"),
                        TRANSACTION_NO,
                        null,
                        NOW,
                        "SHPAY-ORDER-1");

        assertThatThrownBy(() -> strategy.queryTransferOrder(missingExpected))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage(
                        "SHPay Transfer Order Query expected Amount is missing");
        verify(httpClient, never()).get(any());

        when(httpClient.get(any())).thenReturn(response("""
                {
                  "success": true,
                  "result": {
                    "transNo": "SHPAY-ORDER-1",
                    "outTradeNo": "%s",
                    "transStatus": "SUCCESS",
                    "transAmt": "101"
                  }
                }
                """.formatted(TRANSACTION_NO)));

        assertThatThrownBy(() -> strategy.queryTransferOrder(
                new TransferOrderQueryRequest(
                        queryConfig("transfer-query"),
                        TRANSACTION_NO,
                        new BigDecimal("100"),
                        NOW,
                        "SHPAY-ORDER-1")))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage(
                        "SHPay Transfer Order Query Provider Amount does not match expected Amount");
    }

    @Test
    void callbackContextFailuresRemainPreciseInTheCallbackLog()
            throws Exception {
        Map<String, String> fields = callbackFields();
        fields.put("transAmt", "40.00");
        signCallback(fields);
        MockHttpServletRequest request = jsonRequest(fields);
        request.setMethod("GET");

        strategy.handleCollectionCallback(
                callbackContext(), request, new MockHttpServletResponse());

        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogs).appendIndependent(log.capture());
        assertThat(log.getValue().getMessage())
                .isEqualTo("SHPay Callback HTTP method must be POST");
    }

    @Test
    void callbackDistinguishesMissingContextFromMissingConfig()
            throws Exception {
        Map<String, String> fields = callbackFields();
        fields.put("transAmt", "40.00");
        signCallback(fields);

        strategy.handleCollectionCallback(
                null,
                jsonRequest(fields),
                new MockHttpServletResponse());

        ArgumentCaptor<ProviderCallbackLogBo> contextLog =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogs).appendIndependent(contextLog.capture());
        assertThat(contextLog.getValue().getMessage())
                .isEqualTo("SHPay Collection Callback context is missing");
    }

    private void assertBalanceQueryFailure(String message) {
        assertThatThrownBy(() -> strategy.queryMchBalance(
                new MchBalanceQueryRequest(queryConfig("balance"))))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage(message);
    }

    @ParameterizedTest
    @ValueSource(strings = {"mapping", "application"})
    void callbackDistinguishesInvalidAmountsFromApplicationFailures(String scenario) throws Exception {
        Map<String, String> fields = callbackFields();
        fields.put("transAmt", scenario.equals("mapping") ? "-1" : "40.1234");
        signCallback(fields);
        if (scenario.equals("application")) {
            when(subTransactions.apply(any())).thenThrow(new IllegalStateException("application unavailable"));
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            strategy.handleCollectionCallback(callbackContext(), jsonRequest(fields), response);
            Level level = scenario.equals("mapping") ? Level.WARN : Level.ERROR;
            String phase = scenario.equals("mapping") ? "RESULT_MAPPING" : "BUSINESS_APPLY";
            assertThat(capture.messages(level)).anySatisfy(message -> assertThat(message)
                    .contains("event=payment.callback.provider.failed", "phase=" + phase));
        }
        assertThat(response.getStatus()).isEqualTo(scenario.equals("mapping") ? 400 : 500);
        if (scenario.equals("mapping")) {
            verify(subTransactions, never()).apply(any());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"HTTP_STATUS", "PROVIDER_RESULT", "RESPONSE_PARSE", "RESPONSE_BIND", "RESULT_MAPPING", "HTTP_EXCHANGE"})
    void queryLogsPreciseFailuresWithoutLeakingSignedGetParameters(String phase) throws Exception {
        String body = """
                {"success":true,"result":{"transNo":"SHPAY-ORDER-1","outTradeNo":"%s","transStatus":"%s","transAmt":"40.1234"}}
                """.formatted(phase.equals("RESPONSE_BIND") ? "other-order" : TRANSACTION_NO,
                        phase.equals("RESULT_MAPPING") ? "UNKNOWN" : "SUCCESS");
        if (phase.equals("PROVIDER_RESULT")) body = """
                {"success":false,"code":"DENIED","message":"Query denied secret=private-key sign=private-sign"}
                """;
        if (phase.equals("RESPONSE_PARSE")) body = "{\"secret\":\"private-key\",\"sign\":invalid-private-token}";
        when(httpClient.get(any())).thenReturn(ProviderHttpResponse.fromBytes(
                phase.equals("HTTP_STATUS") ? 503 : 200, body.getBytes(StandardCharsets.UTF_8), "application/json"));
        if (phase.equals("HTTP_EXCHANGE")) when(httpClient.get(any()))
                .thenThrow(new PaymentProviderTransportException("connection timed out secret=private-key"));
        assertThatThrownBy(() -> strategy.queryCollectionOrder(new CollectionOrderQueryRequest(
                queryConfig("pay-query"), TRANSACTION_NO, new BigDecimal("100.12"), NOW, "SHPAY-ORDER-1")))
                .isInstanceOf(PaymentQueryExecutionException.class);
        Level level = phase.equals("HTTP_EXCHANGE") ? Level.ERROR : Level.WARN;
        assertThat(logs.messages(level)).anySatisfy(message -> assertThat(message)
                .contains("phase=" + phase, "transactionNo=" + TRANSACTION_NO));
        assertThat(logs.messages()).doesNotContain("private-key", "private-sign", "invalid-private-token", SECRET, "mchtId=", "outTradeNo=");
        if (phase.equals("PROVIDER_RESULT")) assertThat(logs.messages()).contains(
                "responseVerified=false", "providerCode=DENIED", "providerReason=Query denied");
        if (phase.equals("HTTP_STATUS")) assertThat(logs.messages()).contains("httpStatus=503", "not successful: 503");
        org.mockito.InOrder order = org.mockito.Mockito.inOrder(rateLimiter, httpClient);
        order.verify(rateLimiter).acquire(TRANSACTION_NO);
        order.verify(httpClient).get(any());
    }

    @Test
    void rateLimitedQueryIsInfoAndDoesNotSendHttp() throws Exception {
        when(rateLimiter.acquire(TRANSACTION_NO)).thenReturn(QueryRateLimitDecision.denied(Duration.ofSeconds(5)));
        assertThatThrownBy(() -> strategy.queryCollectionOrder(new CollectionOrderQueryRequest(
                queryConfig("pay-query"), TRANSACTION_NO, BigDecimal.TEN, NOW, null)))
                .isInstanceOf(PaymentOrderQueryRateLimitedException.class);
        assertThat(logs.messages()).contains("queryResult=RATE_LIMITED", "retryAfterMs=5000").doesNotContain("stack=");
        assertThat(logs.messages(Level.WARN)).isEmpty();
        assertThat(logs.messages(Level.ERROR)).isEmpty();
        verify(httpClient, never()).get(any());
    }

    /** SHPay 查询响应没有回调签名；诊断必须反映实际 HTTP 与字段绑定检查，不能声称已验签。 */
    @Test
    void unsignedQueryResponseDoesNotClaimSignatureVerification() throws Exception {
        when(httpClient.get(any())).thenReturn(response("""
                {"success":true,"result":{"appId":6293704266165152,"currency":"NGN","availableAmt":"0"}}
                """));
        try (PaymentLogCapture capture = new PaymentLogCapture(Level.DEBUG)) {
            strategy.queryMchBalance(new MchBalanceQueryRequest(99L, queryConfig("balance")));
            assertThat(capture.messages()).contains("phase=REQUEST_SIGN", "phase=RESPONSE_BIND", "queryResult=SUCCEEDED")
                    .doesNotContain("phase=RESPONSE_VERIFY", "phase=RESPONSE_VERIFIED", SECRET, "mchtId=", "sign=");
        }
        verify(rateLimiter, never()).acquire(any());
    }

    private CollectionInitiationRequest collectionRequest() {
        return new CollectionInitiationRequest(
                new CollectionChannelConfig(
                        "6292584686667904",
                        "6293704266165152",
                        null,
                        URI.create("https://provider.example.test/pay-in"),
                        SECRET),
                TRANSACTION_NO,
                new BigDecimal("100.120000"),
                NOW,
                URI.create("https://api.example.test/callback"),
                URI.create("https://mobile.example.test/return"),
                "Deposit " + TRANSACTION_NO);
    }

    private PaymentQueryConfig queryConfig(String operation) {
        return new PaymentQueryConfig(
                "6292584686667904",
                "6293704266165152",
                null,
                URI.create("https://provider.example.test/" + operation),
                SECRET);
    }

    private CollectionCallbackContext callbackContext() {
        return new CollectionCallbackContext(
                77L,
                new CollectionCallbackConfig(
                        "6292584686667904",
                        SECRET),
                TRANSACTION_NO,
                new BigDecimal("100.120000"),
                "SHPAY-ORDER-1");
    }

    private Map<String, String> callbackFields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("completionTime", "2026-08-26 01:00:00");
        fields.put("event", "PAYIN");
        fields.put("outTradeNo", TRANSACTION_NO);
        fields.put("paymentTransNo", "PAYMENT-ORDER-1");
        fields.put("reference", "PAYMENT-REF-1");
        fields.put("transNo", "SHPAY-ORDER-1");
        fields.put("transStatus", "SUCCESS");
        return fields;
    }

    private void signCallback(Map<String, String> fields) {
        Map<String, String> signedFields = new LinkedHashMap<>();
        signedFields.put("event", fields.get("event"));
        signedFields.put("outTradeNo", fields.get("outTradeNo"));
        signedFields.put("transNo", fields.get("transNo"));
        signedFields.put("transStatus", fields.get("transStatus"));
        signedFields.put("transAmt", fields.get("transAmt"));
        signedFields.put("completionTime", fields.get("completionTime"));
        fields.put("sign", signer.sign(signedFields, SECRET));
    }

    private MockHttpServletRequest jsonRequest(Map<String, String> fields)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContentType("application/json");
        request.setContent(objectMapper.writeValueAsBytes(fields));
        return request;
    }

    private ProviderHttpResponse response(String body) throws Exception {
        return ProviderHttpResponse.fromBytes(
                200,
                body.getBytes(StandardCharsets.UTF_8),
                "application/json");
    }

    private PaymentSubTransactionResult applied() {
        return new PaymentSubTransactionResult(
                PaymentSubTransactionStatus.APPLIED, 88L);
    }
}
