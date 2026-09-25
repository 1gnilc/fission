package com.gnilc.fission.payment.strategy.provider.kakapay;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.PaymentProviderTransportException;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.payment.strategy.callback.CallbackResponseWriter;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackExecutor;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackContext;
import com.gnilc.fission.payment.strategy.collection.CollectionChannelConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderStatus;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationNotSentException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.payment.strategy.exception.PaymentOrderQueryRateLimitedException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import com.gnilc.fission.payment.strategy.initiation.PaymentInitiationRecorder;
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.query.PaymentOrderQueryRateLimiter;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.query.QueryRateLimitDecision;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackContext;
import com.gnilc.fission.payment.strategy.transfer.TransferChannelConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderStatus;
import com.gnilc.fission.payment.strategy.transfer.TransferRecipient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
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

class KakaPayPaymentChannelStrategyTest {
    private static final String REFERENCE = "PT20260917010203000000000";
    private static final String SECRET = "test-secret";
    private static final String CONFIGURED_CHANNEL = "15003";
    private static final URI ENDPOINT = URI.create("https://provider.test/api/v1/payment/");
    private static final Instant NOW = Instant.parse("2026-09-17T01:02:03Z");
    private static final BigDecimal AMOUNT = new BigDecimal("100.00");

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final KakaPaySigner signer = new KakaPaySigner();
    private final PaymentProviderHttpClient httpClient = mock(PaymentProviderHttpClient.class);
    private final PaymentOrderQueryRateLimiter rateLimiter = mock(PaymentOrderQueryRateLimiter.class);
    private final PaymentSubTransactionApplication subTransactions = mock(PaymentSubTransactionApplication.class);
    private final ProviderCallbackLogService callbackLogs = mock(ProviderCallbackLogService.class);
    private KakaPayPaymentChannelStrategy strategy;

    @BeforeEach
    void setUp() {
        when(rateLimiter.acquire(any())).thenReturn(QueryRateLimitDecision.allowed());
        when(callbackLogs.appendIndependent(any())).thenReturn(true);
        strategy = new KakaPayPaymentChannelStrategy(
                new ProviderInitiationExchange(httpClient, mock(PaymentInitiationRecorder.class)),
                httpClient, rateLimiter, signer, objectMapper, subTransactions,
                new ProviderCallbackExecutor(objectMapper, callbackLogs,
                        new CallbackResponseWriter(), Clock.fixed(NOW, ZoneOffset.UTC)));
    }

    @Test
    void collectionSendsNgnJsonAndBindsTheUnsignedHttpsResponse() throws Exception {
        respond(Map.of("statusCode", "success", "statusMessage", "success",
                "merchantId", "merchant-1", "reference", REFERENCE, "amount", "100.00",
                "payUrl", "https://cashier.test/order#/NGN_TRANSFER", "transactionId", "KAKA-1"));

        var result = strategy.initiateCollection(collectionRequest(AMOUNT));

        assertThat(result.getCheckoutUrl()).isEqualTo(URI.create("https://cashier.test/order#/NGN_TRANSFER"));
        assertThat(result.getProviderTransactionNo()).isEqualTo("KAKA-1");
        JsonNode sent = sentBody();
        assertThat(sent.size()).isEqualTo(12);
        assertThat(sent.path("eventType").textValue()).isEqualTo("payin.order.create");
        assertThat(sent.path("currency").textValue()).isEqualTo("NGN");
        assertThat(sent.path("payMethod").textValue()).isEqualTo(CONFIGURED_CHANNEL);
        assertThat(sent.path("amount").textValue()).isEqualTo("100.00");
        assertThat(sent.path("customerName").textValue()).matches("[A-Z][a-z]+ [A-Z][a-z]+");
        assertThat(sent.path("customerEmail").textValue()).matches("[a-z0-9]+@gmail\\.com");
        assertThat(sent.path("customerPhone").textValue()).matches("234[0-9]{10}");
        Map<String, String> fields = new LinkedHashMap<>();
        sent.fields().forEachRemaining(field -> fields.put(field.getKey(), field.getValue().textValue()));
        assertThat(signer.verify(fields, SECRET, sent.path("sign").textValue())).isTrue();
    }

    @Test
    void transferUsesTheRealRecipientPhoneAndGeneratedEmail() throws Exception {
        respond(Map.of("statusCode", "success", "statusMessage", "success", "transactionId", "KAKA-2"));

        assertThat(strategy.initiateTransfer(transferRequest()).getProviderTransactionNo()).isEqualTo("KAKA-2");

        JsonNode sent = sentBody();
        assertThat(sent.path("eventType").textValue()).isEqualTo("payout.order.create");
        assertThat(sent.path("bankCode").textValue()).isEqualTo("044");
        assertThat(sent.path("name").textValue()).isEqualTo("Ada Test");
        assertThat(sent.path("accountNumber").textValue()).isEqualTo("0123456789");
        assertThat(sent.path("email").textValue()).matches("[a-z0-9]+@gmail\\.com");
        assertThat(sent.path("phone").textValue()).isEqualTo("2348012345678");
        assertThat(sent.has("payMethod")).isFalse();
    }

    @Test
    void excessiveAmountPrecisionFailsBeforeProviderIo() throws Exception {
        assertThatThrownBy(() -> strategy.initiateCollection(collectionRequest(new BigDecimal("100.001"))))
                .isInstanceOf(PaymentInitiationNotSentException.class);
        verify(httpClient, never()).postJson(any(), any());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void missingCollectionChannelIsRejectedBeforeSending(String providerChannelCode) throws Exception {
        var request = new CollectionInitiationRequest(
                new CollectionChannelConfig("merchant-1", providerChannelCode, ENDPOINT, SECRET),
                REFERENCE, AMOUNT, NOW, URI.create("https://callback.test/collection"), null, "Deposit");

        assertThatThrownBy(() -> strategy.initiateCollection(request))
                .isInstanceOf(PaymentInitiationNotSentException.class);
        verify(httpClient, never()).postJson(any(), any());
    }

    @Test
    void explicitFailureIsRejectedWhileTransportAndMalformedResponsesRemainUncertain() throws Exception {
        respond(Map.of("statusCode", "fail", "statusMessage", "Bank create order error"));
        assertThatThrownBy(() -> strategy.initiateTransfer(transferRequest()))
                .isInstanceOf(PaymentInitiationRejectedException.class);
        when(httpClient.postJson(any(), any())).thenThrow(new PaymentProviderTransportException("timeout", null));
        assertThatThrownBy(() -> strategy.initiateTransfer(transferRequest()))
                .isInstanceOf(PaymentInitiationUncertainException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"statusCode\":\"success\"}",
            "{\"statusCode\":\"success\",\"statusCode\":\"fail\"}"})
    void incompleteOrAmbiguousAcknowledgementsAreNotAccepted(String body) throws Exception {
        when(httpClient.postJson(any(), any())).thenReturn(response(body));
        assertThatThrownBy(() -> strategy.initiateTransfer(transferRequest()))
                .isInstanceOf(PaymentInitiationUncertainException.class);
    }

    @Test
    void collectionRejectsAResponseBoundToAnotherOrder() throws Exception {
        respond(Map.of("statusCode", "success", "merchantId", "merchant-1",
                "reference", "ANOTHER-ORDER", "amount", "100.00",
                "payUrl", "https://cashier.test/order", "transactionId", "KAKA-1"));
        assertThatThrownBy(() -> strategy.initiateCollection(collectionRequest(AMOUNT)))
                .isInstanceOf(PaymentInitiationUncertainException.class);
    }

    @ParameterizedTest
    @CsvSource({"success, SUCCEEDED, 95.00", "fail, FAILED, 0.00", "waiting, UNPAID, 0.00"})
    void collectionQueryUsesOrderStateAndActualPaymentWithoutInventingAProviderId(
            String state, CollectionOrderStatus expected, String paid) throws Exception {
        respond(Map.of("statusCode", "success", "merchantId", "merchant-1", "reference", REFERENCE,
                "state", state, "amount", "100.00", "realAmount", paid));

        var result = strategy.queryCollectionOrder(collectionQuery());

        assertThat(result.getStatus()).isEqualTo(expected);
        assertThat(result.getProviderTransactionNo()).isNull();
        assertThat(result.getPaidAmount()).isEqualByComparingTo(paid);
        assertThat(sentBody().path("eventType").textValue()).isEqualTo("payin.order.query");
    }

    @ParameterizedTest
    @CsvSource({"success, SUCCEEDED", "fail, FAILED", "waiting, PROCESSING"})
    void transferQuerySeparatesQuerySuccessFromPaymentSuccess(
            String state, TransferOrderStatus expected) throws Exception {
        respond(transferQueryResponse(state));

        var result = strategy.queryTransferOrder(transferQuery());

        assertThat(result.getStatus()).isEqualTo(expected);
        assertThat(result.getTransferAmount()).isEqualByComparingTo(AMOUNT);
        assertThat(sentBody().path("eventType").textValue()).isEqualTo("payout.order.query");
    }

    @Test
    void collectionQueryBindsTheTransactionIdReturnedByTheLiveNgnGateway() throws Exception {
        Map<String, String> fields = new LinkedHashMap<>(Map.of(
                "statusCode", "success", "merchantId", "merchant-1", "reference", REFERENCE,
                "transactionId", "KAKA-1", "state", "waiting", "amount", "100.0000", "realAmount", "0.00"));
        respond(fields);
        assertThat(strategy.queryCollectionOrder(collectionQuery()).getProviderTransactionNo()).isEqualTo("KAKA-1");
        fields.put("transactionId", "ANOTHER-PROVIDER-ORDER");
        respond(fields);
        assertThatThrownBy(() -> strategy.queryCollectionOrder(collectionQuery()))
                .isInstanceOf(PaymentQueryExecutionException.class);
    }

    @ParameterizedTest
    @CsvSource({"merchantId, other", "reference, other", "transactionId, other", "currency, USD",
            "amount, 99", "realAmount, 99", "state, unknown", "statusCode, fail"})
    void transferQueryRejectsUnboundOrInconsistentProviderFacts(String field, String value) throws Exception {
        Map<String, String> fields = transferQueryResponse("success");
        fields.put(field, value);
        respond(fields);
        assertThatThrownBy(() -> strategy.queryTransferOrder(transferQuery()))
                .isInstanceOf(PaymentQueryExecutionException.class);
    }

    @Test
    void rateLimitedOrderQueriesDoNotCallTheProvider() throws Exception {
        when(rateLimiter.acquire(REFERENCE)).thenReturn(QueryRateLimitDecision.denied(Duration.ofSeconds(20)));
        assertThatThrownBy(() -> strategy.queryCollectionOrder(collectionQuery()))
                .isInstanceOf(PaymentOrderQueryRateLimitedException.class);
        verify(httpClient, never()).postJson(any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.0000", "123.4500"})
    void balanceReadsOnlyNgnAndKeepsItsExactPrecisionWithoutOrderRateLimiting(String balance) throws Exception {
        respond(Map.of("statusCode", "success", "merchantId", "merchant-1",
                "currency", Map.of("NGN", balance, "USD", "8000")));
        var result = strategy.queryMchBalance(new MchBalanceQueryRequest(queryConfig()));
        assertThat(result.getAvailableAmount()).isEqualByComparingTo(balance);
        assertThat(result.getTotalAmount()).isNull();
        assertThat(result.getFrozenAmount()).isNull();
        assertThat(sentBody().path("eventType").textValue()).isEqualTo("balance.query");
        verify(rateLimiter, never()).acquire(any());
    }

    @Test
    void missingNgnBalanceIsNotReportedAsZero() throws Exception {
        respond(Map.of("statusCode", "success", "merchantId", "merchant-1", "currency", Map.of("USD", "8000")));
        assertThatThrownBy(() -> strategy.queryMchBalance(new MchBalanceQueryRequest(queryConfig())))
                .isInstanceOf(PaymentQueryExecutionException.class);
    }

    @Test
    void collectionCallbackAppliesActualPaymentAndExcludesDiagnosticFailReasonFromSignature() throws Exception {
        Map<String, String> fields = collectionCallback("success");
        fields.put("realAmount", "95.25");
        fields.put("sign", signer.sign(fields, SECRET));
        fields.put("failReason", "unsigned provider diagnostic");
        when(subTransactions.apply(any())).thenReturn(new PaymentSubTransactionResult(PaymentSubTransactionStatus.APPLIED, 8L));
        MockHttpServletResponse response = collectionCallbackResponse(fields);

        assertThat(response.getContentAsString()).isEqualTo("ok");
        ArgumentCaptor<VerifiedPaymentSubTransaction> fact = ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(subTransactions).apply(fact.capture());
        assertThat(fact.getValue().getAmount()).isEqualByComparingTo("95.25");
        assertThat(fact.getValue().getPaymentType()).isEqualTo(PaymentSubTransactionType.INITIAL);
        assertThat(fact.getValue().getPaymentNo()).isEqualTo("KAKA-1");
        assertThat(callbackLog().getResult()).isEqualTo(ProviderCallbackLogResult.APPLIED);
    }

    @ParameterizedTest
    @CsvSource({"DUPLICATE, 200, ok", "CONFLICT, 409, fail"})
    void callbackAcknowledgesDuplicatesButDoesNotAcknowledgeConflictingPayments(
            PaymentSubTransactionStatus status, int httpStatus, String acknowledgement) throws Exception {
        when(subTransactions.apply(any())).thenReturn(new PaymentSubTransactionResult(status, 8L));
        MockHttpServletResponse response = collectionCallbackResponse(signed(collectionCallback("success")));
        assertThat(response.getStatus()).isEqualTo(httpStatus);
        assertThat(response.getContentAsString()).isEqualTo(acknowledgement);
        assertThat(callbackLog().getPaymentSubTransactionId()).isEqualTo(8L);
    }

    @Test
    void tamperedCallbackNeverReachesSettlement() throws Exception {
        Map<String, String> fields = signed(collectionCallback("success"));
        fields.put("realAmount", "999.00");
        assertThat(collectionCallbackResponse(fields).getStatus()).isEqualTo(400);
        verify(subTransactions, never()).apply(any());
    }

    @ParameterizedTest
    @CsvSource({"merchantId, other", "reference, other", "transactionId, other", "payMethod, 15001", "payMethod, 15002",
            "amount, 99.00", "realAmount, 0", "realAmount, 1.001", "state, unknown"})
    void signedButInconsistentCallbacksNeverReachSettlement(String field, String value) throws Exception {
        Map<String, String> fields = collectionCallback("success");
        fields.put(field, value);
        assertThat(collectionCallbackResponse(signed(fields)).getStatus()).isEqualTo(400);
        verify(subTransactions, never()).apply(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"waiting", "fail"})
    void unsuccessfulCollectionsAreRecordedWithoutCreditingFunds(String state) throws Exception {
        Map<String, String> fields = collectionCallback(state);
        fields.put("realAmount", "0.00");
        assertThat(collectionCallbackResponse(signed(fields)).getContentAsString()).isEqualTo("ok");
        assertThat(callbackLog().getResult()).isEqualTo(ProviderCallbackLogResult.RECORDED);
        verify(subTransactions, never()).apply(any());
    }

    @ParameterizedTest
    @CsvSource({"success, SUCCEEDED, 100.00", "fail, FAILED, 0.00"})
    void transferCallbackUsesExistingTransferSettlement(String state, PaymentSubTransactionOutcome outcome,
            String paidAmount) throws Exception {
        Map<String, String> fields = transferCallback(state, paidAmount);
        when(subTransactions.apply(any())).thenReturn(new PaymentSubTransactionResult(PaymentSubTransactionStatus.APPLIED, 9L));
        assertThat(transferCallbackResponse(signed(fields)).getContentAsString()).isEqualTo("ok");
        ArgumentCaptor<VerifiedPaymentSubTransaction> fact = ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(subTransactions).apply(fact.capture());
        assertThat(fact.getValue().getOutcome()).isEqualTo(outcome);
        assertThat(fact.getValue().getAmount()).isEqualByComparingTo(AMOUNT);
        assertThat(fact.getValue().getPaymentNo()).isEqualTo("KAKA-1");
    }

    @ParameterizedTest
    @CsvSource({"realAmount, 99.00", "currency, USD", "state, unknown"})
    void transferCallbacksRejectInvalidSettlementFacts(String field, String value) throws Exception {
        Map<String, String> fields = transferCallback("success", "100.00");
        fields.put(field, value);
        assertThat(transferCallbackResponse(signed(fields)).getStatus()).isEqualTo(400);
        verify(subTransactions, never()).apply(any());
    }

    @Test
    void waitingTransferIsRecordedWithoutCompletingTheWithdrawal() throws Exception {
        assertThat(transferCallbackResponse(signed(transferCallback("waiting", "0.00")))
                .getContentAsString()).isEqualTo("ok");
        assertThat(callbackLog().getResult()).isEqualTo(ProviderCallbackLogResult.RECORDED);
        verify(subTransactions, never()).apply(any());
    }

    @Test
    void transferRejectsAnInvalidRealPhoneBeforeProviderIo() throws Exception {
        TransferInitiationRequest request = transferRequest();
        var invalid = new TransferInitiationRequest(request.getConfig(), request.getTransactionNo(),
                request.getAmount(), request.getInitiatedAt(), request.getCallbackUrl(), request.getDescription(),
                new TransferRecipient("044", "Test Bank", "Ada Test", "0123456789", "234", "2348012345678"));
        assertThatThrownBy(() -> strategy.initiateTransfer(invalid))
                .isInstanceOf(PaymentInitiationNotSentException.class);
        verify(httpClient, never()).postJson(any(), any());
    }

    private CollectionInitiationRequest collectionRequest(BigDecimal amount) {
        return new CollectionInitiationRequest(new CollectionChannelConfig("merchant-1", CONFIGURED_CHANNEL, ENDPOINT, SECRET),
                REFERENCE, amount, NOW, URI.create("https://callback.test/collection"),
                URI.create("https://customer.test/#/fund/deposit?paymentReturn=1"), "Deposit");
    }

    private TransferInitiationRequest transferRequest() {
        return new TransferInitiationRequest(new TransferChannelConfig("merchant-1", CONFIGURED_CHANNEL, ENDPOINT, SECRET),
                REFERENCE, AMOUNT, NOW, URI.create("https://callback.test/transfer"), "Withdrawal",
                new TransferRecipient("044", "Test Bank", "Ada Test", "0123456789", "234", "8012345678"));
    }

    private PaymentQueryConfig queryConfig() {
        return new PaymentQueryConfig("merchant-1", CONFIGURED_CHANNEL, ENDPOINT, SECRET);
    }

    private CollectionOrderQueryRequest collectionQuery() {
        return new CollectionOrderQueryRequest(queryConfig(), REFERENCE, AMOUNT, NOW, "KAKA-1");
    }

    private TransferOrderQueryRequest transferQuery() {
        return new TransferOrderQueryRequest(queryConfig(), REFERENCE, AMOUNT, NOW, "KAKA-1");
    }

    private Map<String, String> transferQueryResponse(String state) {
        return new LinkedHashMap<>(Map.of("statusCode", "success", "merchantId", "merchant-1",
                "reference", REFERENCE, "state", state, "amount", "100.00", "realAmount", "100.00",
                "currency", "NGN", "transactionId", "KAKA-1"));
    }

    private Map<String, String> collectionCallback(String state) {
        return new LinkedHashMap<>(Map.of("merchantId", "merchant-1", "reference", REFERENCE,
                "amount", "100.00", "realAmount", "100.00", "state", state,
                "transactionId", "KAKA-1", "payMethod", CONFIGURED_CHANNEL));
    }

    private Map<String, String> transferCallback(String state, String paidAmount) {
        Map<String, String> fields = collectionCallback(state);
        fields.remove("payMethod");
        fields.put("currency", "NGN");
        fields.put("realAmount", paidAmount);
        return fields;
    }

    private Map<String, String> signed(Map<String, String> fields) {
        fields.put("sign", signer.sign(fields, SECRET));
        return fields;
    }

    private MockHttpServletRequest callbackRequest(Map<String, String> fields) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/callback");
        request.setContentType("application/json");
        request.setContent(objectMapper.writeValueAsBytes(fields));
        return request;
    }

    private MockHttpServletResponse collectionCallbackResponse(Map<String, String> fields) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        strategy.handleCollectionCallback(new CollectionCallbackContext(1L,
                new CollectionCallbackConfig("merchant-1", CONFIGURED_CHANNEL, SECRET), REFERENCE, AMOUNT, "KAKA-1"),
                callbackRequest(fields), response);
        return response;
    }

    private MockHttpServletResponse transferCallbackResponse(Map<String, String> fields) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        strategy.handleTransferCallback(new TransferCallbackContext(1L,
                new TransferCallbackConfig("merchant-1", SECRET), REFERENCE, AMOUNT, "KAKA-1"),
                callbackRequest(fields), response);
        return response;
    }

    private ProviderCallbackLogBo callbackLog() {
        ArgumentCaptor<ProviderCallbackLogBo> log = ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogs).appendIndependent(log.capture());
        return log.getValue();
    }

    private void respond(Object body) throws Exception {
        when(httpClient.postJson(any(), any())).thenReturn(response(objectMapper.writeValueAsString(body)));
    }

    private ProviderHttpResponse response(String body) throws Exception {
        return ProviderHttpResponse.fromBytes(200, body.getBytes(StandardCharsets.UTF_8), "application/json");
    }

    private JsonNode sentBody() throws Exception {
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(httpClient).postJson(any(), body.capture());
        return objectMapper.readTree(body.getValue());
    }
}
