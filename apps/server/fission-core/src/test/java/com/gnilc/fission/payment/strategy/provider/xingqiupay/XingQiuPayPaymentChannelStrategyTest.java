package com.gnilc.fission.payment.strategy.provider.xingqiupay;

import com.fasterxml.jackson.databind.JsonNode;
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
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import com.gnilc.fission.payment.strategy.initiation.PaymentInitiationRecorder;
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.query.PaymentOrderQueryRateLimiter;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.query.ProviderBank;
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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class XingQiuPayPaymentChannelStrategyTest {
    private static final String REFERENCE = "PT20260918010203000000000";
    private static final String SECRET = "test-secret";
    private static final String APP_ID = "app_test";
    private static final String TIMESTAMP = "1771585830";
    private static final BigDecimal AMOUNT = new BigDecimal("100.00");
    private static final Instant NOW = Instant.parse("2026-09-18T01:02:03Z");
    private final ObjectMapper mapper = new ObjectMapper();
    private final PaymentProviderHttpClient http = mock(PaymentProviderHttpClient.class);
    private final PaymentInitiationRecorder recorder = mock(PaymentInitiationRecorder.class);
    private final PaymentSubTransactionApplication payments = mock(PaymentSubTransactionApplication.class);
    private final ProviderCallbackLogService logs = mock(ProviderCallbackLogService.class);
    private final PaymentOrderQueryRateLimiter limiter = mock(PaymentOrderQueryRateLimiter.class);
    private final List<String> operations = new ArrayList<>();
    private final List<Map<String, String>> requestHeaders = new ArrayList<>();
    private Map<String, Object> channelData;
    private Map<String, Object> data;
    private String sentBody;
    private int createCode;
    private XingQiuPayPaymentChannelStrategy strategy;

    @BeforeEach
    void setup() throws Exception {
        when(logs.appendIndependent(any())).thenReturn(true);
        when(limiter.acquire(any())).thenReturn(QueryRateLimitDecision.allowed());
        when(payments.apply(any())).thenReturn(new PaymentSubTransactionResult(PaymentSubTransactionStatus.APPLIED, 7L));
        channelData = Map.of("list", List.of(Map.of("channel_code", "dynamic-NGN", "currency", "NGN", "usage_type", "both")), "total", 1);
        data = order();
        when(http.get(any(), anyMap())).thenAnswer(call -> {
            URI uri = call.getArgument(0);
            Map<String, String> headers = call.getArgument(1);
            operations.add("GET " + uri.getPath() + "?" + uri.getQuery());
            requestHeaders.add(Map.copyOf(headers));
            return response(Map.of("code", 0, "data", uri.getPath().endsWith("/channels") ? channelData : data));
        });
        when(http.postJson(any(), anyString(), anyMap())).thenAnswer(call -> {
            URI uri = call.getArgument(0);
            sentBody = call.getArgument(1);
            Map<String, String> headers = call.getArgument(2);
            operations.add("POST " + uri.getPath());
            requestHeaders.add(Map.copyOf(headers));
            return response(Map.of("code", createCode, "data", data));
        });
        strategy = new XingQiuPayPaymentChannelStrategy(new ProviderInitiationExchange(http, recorder), http, limiter,
                new XingQiuPaySigner(), mapper, payments,
                new ProviderCallbackExecutor(mapper, logs, new CallbackResponseWriter(), Clock.fixed(NOW, ZoneOffset.UTC)),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void dynamicallyDiscoversEachDirectionAndSignsExactBodiesWithFreshNonces() throws Exception {
        strategy.initiateCollection(collection());
        JsonNode collectionBody = mapper.readTree(sentBody);
        assertThat(collectionBody.path("channel_code").asText()).isEqualTo("dynamic-NGN");
        assertThat(collectionBody.path("amount").asText()).isEqualTo("100");
        assertThat(collectionBody.path("customer_phone").asText()).matches("234[0-9]{10}");
        assertThat(collectionBody.path("customer_email").asText()).matches("[a-z0-9]+@gmail\\.com");
        assertThat(collectionBody.path("customer_name").asText()).matches("[A-Z][a-z]+ [A-Z][a-z]+");
        assertHeaderSignature(requestHeaders.get(0), "");
        assertHeaderSignature(requestHeaders.get(1), sentBody);
        verify(recorder).recordRequest(REFERENCE, sentBody);
        channelData = Map.of("list", List.of(Map.of("channel_code", "new-payout", "currency", "NGN", "usage_type", "payout")), "total", 1);
        strategy.initiateTransfer(transfer("234", "8012345678"));
        JsonNode payout = mapper.readTree(sentBody);
        assertThat(payout.path("channel_code").asText()).isEqualTo("new-payout");
        assertThat(payout.path("receiving_phone").asText()).isEqualTo("2348012345678");
        assertThat(payout.path("receiving_bank_code").asText()).isEqualTo("044");
        assertThat(payout.path("receiving_name").asText()).isEqualTo("Real Holder");
        assertThat(payout.path("receiving_email").asText()).endsWith("@gmail.com");
        assertHeaderSignature(requestHeaders.get(2), "");
        assertHeaderSignature(requestHeaders.get(3), sentBody);
        assertThat(requestHeaders.stream().map(h -> h.get("X-Nonce"))).doesNotHaveDuplicates();
        assertThat(operations).containsExactly("GET /openapi/payin/channels?currency=NGN", "POST /openapi/payin/create",
                "GET /openapi/payout/channels?currency=NGN", "POST /openapi/payout/create");
        verifyNoInteractions(payments);
    }

    @Test
    void choosesFirstApplicableNgnChannelWithoutUsingOtherCurrenciesOrDirections() throws Exception {
        channelData = Map.of("list", List.of(
                Map.of("channel_code", "vnd", "currency", "VND", "usage_type", "payin"),
                Map.of("channel_code", "out", "currency", "NGN", "usage_type", "payout"),
                Map.of("channel_code", "dynamic-NGN", "currency", "NGN", "usage_type", "payin"),
                Map.of("channel_code", "second", "currency", "NGN", "usage_type", "both")), "total", 4);
        strategy.initiateCollection(collection());
        assertThat(mapper.readTree(sentBody).path("channel_code").asText()).isEqualTo("dynamic-NGN");
    }

    @Test
    void unavailableNgnChannelPreventsOrderSubmission() {
        channelData = Map.of("list", List.of(), "total", 0);
        assertThatThrownBy(() -> strategy.initiateCollection(collection())).isInstanceOf(PaymentInitiationNotSentException.class);
        assertThat(operations).hasSize(1);
        verifyNoInteractions(recorder);
    }

    @ParameterizedTest
    @CsvSource({"1,8012345678", "234,08012345678", "234,2348012345678"})
    void invalidRealRecipientPhonePreventsAnyProviderIo(String dialCode, String phone) {
        assertThatThrownBy(() -> strategy.initiateTransfer(transfer(dialCode, phone)))
                .isInstanceOf(PaymentInitiationNotSentException.class);
        verifyNoInteractions(http, recorder);
    }

    @ParameterizedTest
    @ValueSource(ints = {50001, 40011, 59999})
    void uncertainAndExistingOrdersNeverBecomeDefiniteRejectionsOrTriggerFallback(int code) {
        createCode = code;
        assertThatThrownBy(() -> strategy.initiateTransfer(transfer("234", "8012345678")))
                .isInstanceOf(PaymentInitiationUncertainException.class);
        assertThat(operations).hasSize(2);
    }

    @ParameterizedTest
    @ValueSource(ints = {40000, 40004, 40012, 40013, 40014, 50000})
    void documentedRejectionCodesAreDefinite(int code) {
        createCode = code;
        assertThatThrownBy(() -> strategy.initiateCollection(collection())).isInstanceOf(PaymentInitiationRejectedException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"currency", "merchant_order_no", "amount", "channel_code", "payment_url", "trade_no"})
    void invalidCreatedOrderBindingOrMissingCheckoutCannotReportSuccess(String field) {
        data.put(field, "trade_no".equals(field) ? "" : "wrong");
        assertThatThrownBy(() -> strategy.initiateCollection(collection())).isInstanceOf(PaymentInitiationUncertainException.class);
    }

    @Test
    void banksUseDiscoveredPayoutChannelAndRejectIncompleteReplacement() throws Exception {
        data = new LinkedHashMap<>(Map.of("currency", "NGN", "total", 1,
                "list", List.of(Map.of("bank_code", "044", "bank_name", "Bank One"))));
        var banks = strategy.queryBanks(config("payout/banks"));
        assertThat(banks).containsExactly(new ProviderBank("044", "Bank One"));
        assertThat(operations).containsExactly("GET /openapi/payout/channels?currency=NGN", "GET /openapi/payout/banks?channel_code=dynamic-NGN");
        data.put("total", 2);
        assertThatThrownBy(() -> strategy.queryBanks(config("payout/banks")))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .hasMessageContaining("BANK_LIST_FAILED: LIST_INCOMPLETE");
        channelData = Map.of("total", 0, "list", List.of());
        assertThatThrownBy(() -> strategy.queryBanks(config("payout/banks")))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .hasMessageContaining("CHANNEL_DISCOVERY_FAILED: NGN_CHANNEL_UNAVAILABLE");
    }

    @Test
    void balancePreservesDecimalPrecisionAndChecksCurrencyAndTotals() throws Exception {
        data = new LinkedHashMap<>(Map.of("currency", "NGN", "balance", "9007199254740993.123456",
                "frozen_balance", "0.12", "available_balance", "9007199254740993.003456"));
        assertThat(strategy.queryMchBalance(new MchBalanceQueryRequest(config("balance"))).getAvailableAmount())
                .isEqualByComparingTo("9007199254740993.003456");
        data.put("currency", "VND");
        assertThatThrownBy(() -> strategy.queryMchBalance(new MchBalanceQueryRequest(config("balance"))))
                .isInstanceOf(PaymentQueryExecutionException.class);
    }

    @ParameterizedTest
    @CsvSource({"0,UNPAID", "1,SUCCEEDED", "2,FAILED", "3,FAILED"})
    void collectionQueryReturnsActualPaidAmountAndBindsOrder(int state, CollectionOrderStatus expected) throws Exception {
        data.put("status", state);
        var query = new CollectionOrderQueryRequest(config("payin/query"), REFERENCE, AMOUNT, NOW, "XQ-1");
        var result = strategy.queryCollectionOrder(query);
        assertThat(result.getStatus()).isEqualTo(expected);
        assertThat(result.getPaidAmount()).isEqualByComparingTo("95.25");
        data.put("trade_no", "another-order");
        assertThatThrownBy(() -> strategy.queryCollectionOrder(query)).isInstanceOf(PaymentQueryExecutionException.class);
    }

    @ParameterizedTest
    @CsvSource({"0,PROCESSING", "1,PROCESSING", "2,SUCCEEDED", "3,FAILED"})
    void payoutQueriesUseOverallStatusNotAuditOrChannelStatus(int state, TransferOrderStatus expected) throws Exception {
        data.put("status", state);
        data.put("channel_status", "failed");
        data.put("audit_status", "rejected");
        assertThat(strategy.queryTransferOrder(new TransferOrderQueryRequest(config("payout/query"), REFERENCE, AMOUNT, NOW, "XQ-1"))
                .getStatus()).isEqualTo(expected);
    }

    @Test
    void signedRawCallbackUsesActualCollectionAmountAndAcceptsOldDeliveryTimestamp() throws Exception {
        var response = callback("payin", 1, "95.25", null);
        assertThat(response.getStatus()).isEqualTo(200);
        var command = ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(payments).apply(command.capture());
        assertThat(command.getValue().getAmount()).isEqualByComparingTo("95.25");
        assertThat(command.getValue().getPaymentNo()).isEqualTo("XQ-1");
        assertThat(command.getValue().getOutcome()).isEqualTo(PaymentSubTransactionOutcome.SUCCEEDED);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 2, 3, 99})
    void nonSuccessfulCollectionCallbacksAreRecordedWithoutCredit(int status) throws Exception {
        assertThat(callback("payin", status, "100", null).getStatus()).isEqualTo(200);
        verifyNoInteractions(payments);
        assertLogged(ProviderCallbackLogResult.RECORDED);
    }

    @ParameterizedTest
    @CsvSource({"2,SUCCEEDED", "3,FAILED"})
    void payoutCallbacksSettleOnlyFinalOverallStatus(int status, PaymentSubTransactionOutcome outcome) throws Exception {
        assertThat(callback("payout", status, "100", null).getStatus()).isEqualTo(200);
        var command = ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(payments).apply(command.capture());
        assertThat(command.getValue().getOutcome()).isEqualTo(outcome);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 99})
    void nonfinalPayoutCallbacksDoNotSettle(int status) throws Exception {
        assertThat(callback("payout", status, "100", null).getStatus()).isEqualTo(200);
        verifyNoInteractions(payments);
    }

    @ParameterizedTest
    @ValueSource(strings = {"signature", "currency", "merchant_order_no", "trade_no", "timestamp", "order_amount", "duplicate-field"})
    void invalidCallbackCannotCreditOrAcknowledgeSuccess(String invalid) throws Exception {
        assertThat(callback("payin", 1, "95.25", invalid).getStatus()).isEqualTo(400);
        verifyNoInteractions(payments);
        assertLogged(ProviderCallbackLogResult.INVALID);
    }

    @Test
    void payoutAmountMismatchCannotSettle() throws Exception {
        assertThat(callback("payout", 2, "99", null).getStatus()).isEqualTo(400);
        verifyNoInteractions(payments);
    }

    @Test
    void logFailureAndConflictingPaymentCannotAcknowledgeSuccess() throws Exception {
        when(payments.apply(any())).thenReturn(new PaymentSubTransactionResult(PaymentSubTransactionStatus.CONFLICT, 7L));
        assertThat(callback("payin", 1, "95.25", null).getStatus()).isEqualTo(409);
        when(payments.apply(any())).thenReturn(new PaymentSubTransactionResult(PaymentSubTransactionStatus.DUPLICATE, 7L));
        when(logs.appendIndependent(any())).thenReturn(false);
        assertThat(callback("payin", 1, "95.25", null).getStatus()).isEqualTo(500);
    }

    private MockHttpServletResponse callback(String type, int status, String amount, String invalid) throws Exception {
        Map<String, Object> fields = new LinkedHashMap<>(Map.of("trade_no", "XQ-1", "merchant_order_no", REFERENCE,
                "status", status, "amount", amount, "order_type", type, "timestamp", Long.parseLong(TIMESTAMP), "currency", "NGN"));
        if (type.equals("payin")) fields.put("order_amount", "100");
        if (invalid != null && !Set.of("signature", "duplicate-field").contains(invalid)) fields.put(invalid, "wrong");
        String body = " \n" + mapper.writeValueAsString(fields) + "\n";
        if ("duplicate-field".equals(invalid)) body = body.replace("\"status\":" + status, "\"status\":0,\"status\":" + status);
        String signature = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest((body + SECRET + TIMESTAMP).getBytes(StandardCharsets.UTF_8)));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/callback");
        request.setContentType("application/json");
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        request.addHeader("X-Timestamp", TIMESTAMP);
        request.addHeader("X-Signature", "signature".equals(invalid) ? "invalid" : signature);
        var response = new MockHttpServletResponse();
        if (type.equals("payin")) {
            strategy.handleCollectionCallback(new CollectionCallbackContext(1L, new CollectionCallbackConfig("merchant", null, SECRET),
                    REFERENCE, AMOUNT, "XQ-1"), request, response);
        } else {
            strategy.handleTransferCallback(new TransferCallbackContext(1L, new TransferCallbackConfig("merchant", SECRET),
                    REFERENCE, AMOUNT, "XQ-1"), request, response);
        }
        return response;
    }

    private void assertLogged(ProviderCallbackLogResult result) {
        var captor = ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(logs).appendIndependent(captor.capture());
        assertThat(captor.getValue().getResult()).isEqualTo(result);
    }

    private void assertHeaderSignature(Map<String, String> headers, String body) throws Exception {
        String expected = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest((APP_ID + SECRET + headers.get("X-Timestamp") + headers.get("X-Nonce") + body).getBytes(StandardCharsets.UTF_8)));
        assertThat(headers).containsEntry("X-Signature", expected).containsEntry("X-App-ID", APP_ID)
                .containsEntry("X-Secret-Key", SECRET).containsEntry("X-Timestamp", Long.toString(NOW.getEpochSecond()));
    }

    private Map<String, Object> order() {
        return new LinkedHashMap<>(Map.of("trade_no", "XQ-1", "merchant_order_no", REFERENCE, "amount", "100",
                "actual_amount", "95.25", "currency", "NGN", "status", 0, "channel_code", "dynamic-NGN",
                "payment_url", "https://checkout.test/order#/pay"));
    }

    private ProviderHttpResponse response(Object body) throws Exception {
        return ProviderHttpResponse.fromBytes(200, mapper.writeValueAsBytes(body), "application/json");
    }

    private URI endpoint(String path) { return URI.create("https://provider.test/openapi/" + path); }
    private PaymentQueryConfig config(String path) { return new PaymentQueryConfig("merchant", APP_ID, null, endpoint(path), SECRET); }
    private CollectionInitiationRequest collection() {
        return new CollectionInitiationRequest(new CollectionChannelConfig("merchant", APP_ID, null, endpoint("payin/create"), SECRET),
                REFERENCE, AMOUNT, NOW, URI.create("https://callback.test/payin"), null, "Deposit");
    }
    private TransferInitiationRequest transfer(String code, String phone) {
        return new TransferInitiationRequest(new TransferChannelConfig("merchant", APP_ID, null, endpoint("payout/create"), SECRET),
                REFERENCE, AMOUNT, NOW, URI.create("https://callback.test/payout"), "Withdrawal",
                new TransferRecipient("044", "Test Bank", "Real Holder", "0123456789", code, phone));
    }
}
