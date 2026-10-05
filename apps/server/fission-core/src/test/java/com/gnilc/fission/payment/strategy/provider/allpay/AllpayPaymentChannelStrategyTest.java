package com.gnilc.fission.payment.strategy.provider.allpay;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.math.BigDecimal;
import java.net.URI;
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

class AllpayPaymentChannelStrategyTest {
    private static final String REFERENCE = "PT20260923010203000000000";
    private static final String SECRET = "all-test-secret";
    private static final URI ENDPOINT = URI.create("https://provider.test/create");
    private static final Instant NOW = Instant.parse("2026-09-23T01:02:03Z");
    private static final BigDecimal AMOUNT = new BigDecimal("100");
    private final ObjectMapper mapper = new ObjectMapper();
    private final AllpaySigner signer = new AllpaySigner();
    private final PaymentProviderHttpClient http = mock(PaymentProviderHttpClient.class);
    private final PaymentOrderQueryRateLimiter limiter = mock(PaymentOrderQueryRateLimiter.class);
    private final PaymentSubTransactionApplication application = mock(PaymentSubTransactionApplication.class);
    private final ProviderCallbackLogService logs = mock(ProviderCallbackLogService.class);
    private AllpayPaymentChannelStrategy strategy;

    @BeforeEach
    void setUp() {
        when(limiter.acquire(any())).thenReturn(QueryRateLimitDecision.allowed());
        when(logs.appendIndependent(any())).thenReturn(true);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        strategy = new AllpayPaymentChannelStrategy(
                new ProviderInitiationExchange(http, mock(PaymentInitiationRecorder.class)),
                http, limiter, signer, mapper, application,
                new ProviderCallbackExecutor(mapper, logs, new CallbackResponseWriter(), clock), clock);
    }

    @Test
    void collectionSendsMerchantHeaderAndSignedCashierRequest() throws Exception {
        when(http.postJson(any(), any(), any())).thenReturn(response(order("0", "100.00")));
        var result = strategy.initiateCollection(collection());
        assertThat(result.getCheckoutUrl().toString()).isEqualTo("https://cashier.test/pay#/NGN");
        Map<String, String> fields = sentFields();
        assertThat(fields).containsEntry("orderId", REFERENCE).containsEntry("amount", "100.00")
                .containsEntry("timestamp", Long.toString(NOW.toEpochMilli()))
                .containsEntry("returnUrl", "https://mobile.test/#/fund")
                .doesNotContainKeys("account", "pay_type", "appId");
        assertThat(fields.get("customerName")).isNotBlank();
        assertThat(signer.verify(fields, SECRET, fields.get("sign"))).isTrue();
    }

    @Test
    void collectionAcceptsCashierFragmentContainingUnescapedReturnUrlFragment() throws Exception {
        String checkout = "https://webpaykk.nigeriaall.com/nigeria_kk_webpay/#/kk-card-nigeria"
                + "?transactionId=ALL-1&returnUrl=http://localhost:6088/#/fund/deposit?paymentReturn=1";
        byte[] body = mapper.writeValueAsBytes(Map.of("code", 0, "msg", "", "ok", true,
                "data", Map.of("transactionId", "ALL-1", "url", checkout)));
        when(http.postJson(any(), any(), any())).thenReturn(
                ProviderHttpResponse.fromBytes(200, body, "application/json"));

        var result = strategy.initiateCollection(collection());

        assertThat(result.getProviderTransactionNo()).isEqualTo("ALL-1");
        assertThat(result.getCheckoutUrl().toString()).isEqualTo(
                checkout.replace("6088/#", "6088/%23"));
        assertThat(result.getCheckoutUrl().getFragment()).endsWith(
                "returnUrl=http://localhost:6088/#/fund/deposit?paymentReturn=1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)#cashier#return", "https://user:password@cashier.test/#cashier#return"})
    void fragmentEncodingRetainsCheckoutUrlValidation(String checkout) throws Exception {
        Map<String, String> fields = order("0", "100.00");
        fields.put("url", checkout);
        when(http.postJson(any(), any(), any())).thenReturn(response(fields));

        assertThatThrownBy(() -> strategy.initiateCollection(collection()))
                .isInstanceOf(PaymentInitiationUncertainException.class);
    }

    @Test
    void transferUsesSnapshottedRecipientWithoutRoutingIdentity() throws Exception {
        when(http.postJson(any(), any(), any())).thenReturn(response(order("0", "100.00")));
        assertThat(strategy.initiateTransfer(transfer("ZENITH BANK")).getProviderTransactionNo()).isEqualTo("ALL-1");
        Map<String, String> fields = sentFields();
        assertThat(fields).containsEntry("bankCode", "057").containsEntry("accountNo", "0123456789")
                .containsEntry("accountName", "Ada Test").containsEntry("narration", "Withdrawal")
                .containsEntry("timestamp", Long.toString(NOW.toEpochMilli()))
                .doesNotContainKeys("account", "pay_type", "appId");
        assertThat(signer.verify(fields, SECRET, fields.get("sign"))).isTrue();
        verify(application, never()).apply(any());
    }

    @ParameterizedTest
    @CsvSource({"99,0123456789,Withdrawal", "100,01234567,Withdrawal", "100,0123456789,Invalid!"})
    void invalidTransferNeverSends(String amount, String account, String narration) throws Exception {
        TransferInitiationRequest request = new TransferInitiationRequest(
                new TransferChannelConfig("merchant", null, ENDPOINT, SECRET), REFERENCE,
                new BigDecimal(amount), NOW, URI.create("https://api.test/callback"), narration,
                new TransferRecipient("057", "Zenith", "Ada Test", account, "234", "8012345678"));
        assertThatThrownBy(() -> strategy.initiateTransfer(request)).isInstanceOf(PaymentInitiationNotSentException.class);
        verify(http, never()).postJson(any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(ints = {12, 16, 99})
    void duplicateAndUnknownInitiationResultsRemainUncertain(int code) throws Exception {
        when(http.postJson(any(), any(), any())).thenReturn(ProviderHttpResponse.fromBytes(200,
                mapper.writeValueAsBytes(Map.of("code", code)), "application/json"));
        assertThatThrownBy(() -> strategy.initiateTransfer(transfer("ZENITH BANK")))
                .isInstanceOf(PaymentInitiationUncertainException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 3, 6, 10, 13, 14, 15})
    void documentedRejectionsPermitFailedAttemptHandling(int code) throws Exception {
        when(http.postJson(any(), any(), any())).thenReturn(ProviderHttpResponse.fromBytes(200,
                mapper.writeValueAsBytes(Map.of("code", code, "msg", "untrusted provider text")), "application/json"));
        assertThatThrownBy(() -> strategy.initiateTransfer(transfer("ZENITH BANK")))
                .isInstanceOf(com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException.class)
                .hasMessageNotContaining("untrusted provider text");
    }

    @ParameterizedTest
    @CsvSource({"1,SUCCEEDED", "0,UNPAID", "2,FAILED", "3,UNPAID"})
    void collectionQuerySeparatesOriginalAndActualAmounts(String status, CollectionOrderStatus expected) throws Exception {
        when(http.postJson(any(), any(), any())).thenReturn(response(order(status, "100.00")));
        var result = strategy.queryCollectionOrder(new CollectionOrderQueryRequest(query(), REFERENCE, AMOUNT, NOW, "ALL-1"));
        assertThat(result.getStatus()).isEqualTo(expected);
        assertThat(result.getOriginalAmount()).isEqualByComparingTo("100.00");
        assertThat(result.getPaidAmount()).isEqualByComparingTo("95.25");
        assertThat(sentFields()).containsEntry("timestamp", Long.toString(NOW.toEpochMilli()));
        verify(application, never()).apply(any());
    }

    @ParameterizedTest
    @CsvSource({"1,SUCCEEDED", "0,PROCESSING", "2,FAILED", "3,PROCESSING"})
    void transferQueryMapsDocumentedStatuses(String status, TransferOrderStatus expected) throws Exception {
        when(http.postJson(any(), any(), any())).thenReturn(response(order(status, "100.00")));
        assertThat(strategy.queryTransferOrder(new TransferOrderQueryRequest(query(), REFERENCE, AMOUNT, NOW, "ALL-1"))
                .getStatus()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"orderId,other", "transactionId,other", "amount,99"})
    void transferQueryRejectsAnotherOrderOrAmount(String field, String value) throws Exception {
        Map<String, String> fields = order("1", "100.00");
        fields.put(field, value);
        when(http.postJson(any(), any(), any())).thenReturn(response(fields));
        assertThatThrownBy(() -> strategy.queryTransferOrder(
                new TransferOrderQueryRequest(query(), REFERENCE, AMOUNT, NOW, "ALL-1")))
                .isInstanceOf(PaymentQueryExecutionException.class);
    }

    @Test
    void rateLimitStopsQueryBeforeIo() throws Exception {
        when(limiter.acquire(REFERENCE)).thenReturn(QueryRateLimitDecision.denied(Duration.ofSeconds(10)));
        assertThatThrownBy(() -> strategy.queryCollectionOrder(
                new CollectionOrderQueryRequest(query(), REFERENCE, AMOUNT, NOW, "ALL-1")))
                .isInstanceOf(PaymentOrderQueryRateLimitedException.class);
        verify(http, never()).postJson(any(), any(), any());
    }

    @Test
    void balanceBindsMerchantAndReadsSixDecimalAvailableAmount() throws Exception {
        when(http.postJson(any(), any(), any())).thenReturn(response(Map.of(
                "account", "merchant", "balance", "12.345678")));
        assertThat(strategy.queryMchBalance(new MchBalanceQueryRequest(query())).getAvailableAmount())
                .isEqualByComparingTo("12.345678");
    }

    @ParameterizedTest
    @CsvSource({"account,other", "balance,-1", "balance,not-a-number"})
    void invalidBalanceIsNotTreatedAsZero(String field, String value) throws Exception {
        var fields = new LinkedHashMap<>(Map.of("account", "merchant", "balance", "10"));
        fields.put(field, value);
        when(http.postJson(any(), any(), any())).thenReturn(response(fields));
        assertThatThrownBy(() -> strategy.queryMchBalance(new MchBalanceQueryRequest(query())))
                .isInstanceOf(PaymentQueryExecutionException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "not-money", "1.0000001", "100000000000000000"})
    void invalidCollectionAmountNeverReachesSettlement(String amount) throws Exception {
        var response = collectionCallback(order("1", amount), false);
        assertThat(response.getStatus()).isEqualTo(400);
        verify(application, never()).apply(any());
    }

    @ParameterizedTest
    @CsvSource({"account,other", "orderId,other", "transactionId,other"})
    void signedButUnboundCollectionIsRejected(String field, String value) throws Exception {
        var fields = order("1", "95.25");
        fields.put(field, value);
        assertThat(collectionCallback(fields, false).getStatus()).isEqualTo(400);
        verify(application, never()).apply(any());
    }

    @Test
    void tamperedExtensionInvalidatesCallbackSignature() throws Exception {
        assertThat(collectionCallback(order("1", "95.25"), true).getStatus()).isEqualTo(400);
        verify(application, never()).apply(any());
    }

    @ParameterizedTest
    @CsvSource({"1,SUCCEEDED", "2,FAILED"})
    void transferCallbackAppliesOnlyVerifiedFinalOutcome(String status, PaymentSubTransactionOutcome expected) throws Exception {
        when(application.apply(any())).thenReturn(new PaymentSubTransactionResult(PaymentSubTransactionStatus.APPLIED, 1L));
        var response = new MockHttpServletResponse();
        strategy.handleTransferCallback(new TransferCallbackContext(1L, new TransferCallbackConfig("merchant", SECRET),
                REFERENCE, AMOUNT, "ALL-1"), callbackRequest(order(status, "100.00")), response);
        assertThat(response.getContentAsString()).isEqualTo("SUCCESS");
        ArgumentCaptor<VerifiedPaymentSubTransaction> capture = ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(application).apply(capture.capture());
        assertThat(capture.getValue().getOutcome()).isEqualTo(expected);
    }

    @Test
    void transferCallbackRejectsAmountMismatch() throws Exception {
        var response = new MockHttpServletResponse();
        strategy.handleTransferCallback(new TransferCallbackContext(1L, new TransferCallbackConfig("merchant", SECRET),
                REFERENCE, AMOUNT, "ALL-1"), callbackRequest(order("1", "99.00")), response);
        assertThat(response.getStatus()).isEqualTo(400);
        verify(application, never()).apply(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2"})
    void nonSuccessfulCollectionOnlyRecordsLog(String status) throws Exception {
        assertThat(collectionCallback(order(status, "100"), false).getContentAsString()).isEqualTo("SUCCESS");
        verify(application, never()).apply(any());
        ArgumentCaptor<ProviderCallbackLogBo> capture = ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(logs).appendIndependent(capture.capture());
        assertThat(capture.getValue().getResult()).isEqualTo(ProviderCallbackLogResult.RECORDED);
    }

    @Test
    void logFailureDoesNotAcknowledgeSuccess() throws Exception {
        when(logs.appendIndependent(any())).thenReturn(false);
        assertThat(collectionCallback(order("2", "100"), false).getStatus()).isEqualTo(500);
    }

    @Test
    void numericCallbackKeepsSignedDecimalSpelling() throws Exception {
        var fields = order("1", "95.2500");
        fields.put("sign", signer.sign(fields, SECRET));
        String body = mapper.writeValueAsString(fields).replace("\"amount\":\"95.2500\"", "\"amount\":95.2500");
        var request = new MockHttpServletRequest("POST", "/callback");
        request.setContentType("application/json");
        request.setContent(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        when(application.apply(any())).thenReturn(new PaymentSubTransactionResult(PaymentSubTransactionStatus.APPLIED, 1L));
        var response = new MockHttpServletResponse();
        strategy.handleCollectionCallback(new CollectionCallbackContext(1L,
                new CollectionCallbackConfig("merchant", null, SECRET), REFERENCE, AMOUNT, "ALL-1"), request, response);
        assertThat(response.getContentAsString()).isEqualTo("SUCCESS");
        ArgumentCaptor<VerifiedPaymentSubTransaction> capture = ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(application).apply(capture.capture());
        assertThat(capture.getValue().getAmount()).isEqualByComparingTo("95.25");
    }

    private CollectionInitiationRequest collection() {
        return new CollectionInitiationRequest(new CollectionChannelConfig("merchant", null, ENDPOINT, SECRET),
                REFERENCE, AMOUNT, NOW.minusSeconds(3600), URI.create("https://api.test/callback"), URI.create("https://mobile.test/#/fund"), "Deposit");
    }

    private TransferInitiationRequest transfer(String bankName) {
        return new TransferInitiationRequest(new TransferChannelConfig("merchant", null, ENDPOINT, SECRET),
                REFERENCE, AMOUNT, NOW.minusSeconds(3600), URI.create("https://api.test/callback"), "Withdrawal",
                new TransferRecipient("057", bankName, "Ada Test", "0123456789", "234", "8012345678"));
    }

    private PaymentQueryConfig query() {
        return new PaymentQueryConfig("merchant", null, URI.create("https://provider.test/query"), SECRET);
    }

    private Map<String, String> order(String status, String amount) {
        return new LinkedHashMap<>(Map.of("actualAmount", "95.25", "status", status, "account", "merchant",
                "orderId", REFERENCE, "transactionId", "ALL-1", "amount", amount, "url", "https://cashier.test/pay#/NGN"));
    }

    private ProviderHttpResponse response(Map<String, String> fields) throws Exception {
        return ProviderHttpResponse.fromBytes(200, mapper.writeValueAsBytes(Map.of("code", 0, "data", fields)), "application/json");
    }

    private Map<String, String> sentFields() throws Exception {
        ArgumentCaptor<String> capture = ArgumentCaptor.forClass(String.class);
        verify(http).postJson(any(), capture.capture(), org.mockito.ArgumentMatchers.eq(Map.of("account", "merchant")));
        assertThat(mapper.readTree(capture.getValue()).path("timestamp").isIntegralNumber()).isTrue();
        return mapper.readValue(capture.getValue(), new TypeReference<>() {});
    }

    private MockHttpServletRequest callbackRequest(Map<String, String> fields) throws Exception {
        fields.put("sign", signer.sign(fields, SECRET));
        var request = new MockHttpServletRequest("POST", "/callback");
        request.setContentType("application/json");
        request.setContent(mapper.writeValueAsBytes(fields));
        return request;
    }

    private MockHttpServletResponse collectionCallback(Map<String, String> fields, boolean tamper) throws Exception {
        var request = callbackRequest(fields);
        if (tamper) {
            fields.put("extension", "changed-after-signing");
            request.setContent(mapper.writeValueAsBytes(fields));
        }
        var response = new MockHttpServletResponse();
        strategy.handleCollectionCallback(new CollectionCallbackContext(1L,
                new CollectionCallbackConfig("merchant", null, SECRET), REFERENCE, AMOUNT, "ALL-1"), request, response);
        return response;
    }
}
