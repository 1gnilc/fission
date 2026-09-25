package com.gnilc.fission.payment.strategy.provider.dxpay;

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

class DxPayPaymentChannelStrategyTest {
    private static final String REFERENCE = "PT20260923010203000000000";
    private static final String SECRET = "dx-test-secret";
    private static final URI ENDPOINT = URI.create("https://provider.test/create");
    private static final Instant NOW = Instant.parse("2026-09-23T01:02:03Z");
    private static final BigDecimal AMOUNT = new BigDecimal("100");
    private final ObjectMapper mapper = new ObjectMapper();
    private final DxPaySigner signer = new DxPaySigner();
    private final PaymentProviderHttpClient http = mock(PaymentProviderHttpClient.class);
    private final PaymentOrderQueryRateLimiter limiter = mock(PaymentOrderQueryRateLimiter.class);
    private final PaymentSubTransactionApplication application = mock(PaymentSubTransactionApplication.class);
    private final ProviderCallbackLogService logs = mock(ProviderCallbackLogService.class);
    private DxPayPaymentChannelStrategy strategy;

    @BeforeEach
    void setUp() {
        when(limiter.acquire(any())).thenReturn(QueryRateLimitDecision.allowed());
        when(logs.appendIndependent(any())).thenReturn(true);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        strategy = new DxPayPaymentChannelStrategy(
                new ProviderInitiationExchange(http, mock(PaymentInitiationRecorder.class)),
                http, limiter, signer, mapper, application,
                new ProviderCallbackExecutor(mapper, logs, new CallbackResponseWriter(), clock), clock);
    }

    @Test
    void collectionSendsV7SignedJsonAndUsesYul1Cashier() throws Exception {
        when(http.postJson(any(), any())).thenReturn(response(order("0001", "100.00")));
        var result = strategy.initiateCollection(collection());
        assertThat(result.getCheckoutUrl().toString()).isEqualTo("https://cashier.test/pay#/NGN");
        Map<String, String> fields = sentFields();
        assertThat(fields).containsEntry("version", "V7").containsEntry("merchant_no", "merchant")
                .containsEntry("tran_flow", REFERENCE).containsEntry("pay_type", "NGN201")
                .containsEntry("amount", "100.00").containsEntry("product_info", REFERENCE)
                .containsEntry("tran_datetime", Long.toString(NOW.toEpochMilli()))
                .containsEntry("redirect_url", "https://mobile.test/#/fund")
                .doesNotContainKey("acc_no");
        assertThat(fields.get("acc_name")).isNotBlank();
        assertThat(fields.get("pay_email")).matches("[a-z0-9]+@gmail\\.com");
        assertThat(fields.get("pay_phone")).matches("234[0-9]{10}");
        assertThat(signer.verify(fields, SECRET, fields.get("sign"))).isTrue();
    }

    @Test
    void transferUsesSnapshottedBankNameCodeAndAccount() throws Exception {
        when(http.postJson(any(), any())).thenReturn(response(order("0001", "100.00")));
        assertThat(strategy.initiateTransfer(transfer("ZENITH BANK")).getProviderTransactionNo()).isEqualTo("DX-1");
        Map<String, String> fields = sentFields();
        assertThat(fields).containsEntry("bank_code", "NR0090").containsEntry("bank_name", "ZENITH BANK")
                .containsEntry("acc_no", "0123456789").containsEntry("acc_name", "Ada Test")
                .containsEntry("pay_type", "NGN201").containsEntry("pay_method", "BANK")
                .doesNotContainKey("pay_phone");
        assertThat(fields.get("pay_email")).matches("[a-z0-9]+@gmail\\.com");
        assertThat(signer.verify(fields, SECRET, fields.get("sign"))).isTrue();
        verify(application, never()).apply(any());
    }

    @Test
    void missingBankNamePreventsTransferIo() throws Exception {
        assertThatThrownBy(() -> strategy.initiateTransfer(transfer(null)))
                .isInstanceOf(PaymentInitiationNotSentException.class);
        verify(http, never()).postJson(any(), any());
    }

    @ParameterizedTest
    @CsvSource({"code,9", "tran_flow,other", "amount,99", "status,0005"})
    void untrustedInitiationResultRemainsUncertain(String field, String value) throws Exception {
        Map<String, String> fields = order("0001", "100.00");
        fields.put(field, value);
        when(http.postJson(any(), any())).thenReturn(response(fields));
        assertThatThrownBy(() -> strategy.initiateTransfer(transfer("ZENITH BANK")))
                .isInstanceOf(PaymentInitiationUncertainException.class);
        verify(application, never()).apply(any());
    }

    @ParameterizedTest
    @CsvSource({"0000,SUCCEEDED", "0001,UNPAID", "0003,FAILED", "0005,FAILED", "0010,UNPAID"})
    void collectionQueryReturnsActualAmountOnlyWhenSuccessful(String status, CollectionOrderStatus expected) throws Exception {
        when(http.postJson(any(), any())).thenReturn(response(order(status, "95.25")));
        var result = strategy.queryCollectionOrder(new CollectionOrderQueryRequest(query(), REFERENCE, AMOUNT, NOW, "DX-1"));
        assertThat(result.getStatus()).isEqualTo(expected);
        assertThat(result.getOriginalAmount()).isNull();
        if (expected == CollectionOrderStatus.SUCCEEDED) {
            assertThat(result.getPaidAmount()).isEqualByComparingTo("95.25");
        } else {
            assertThat(result.getPaidAmount()).isNull();
        }
        assertThat(sentFields()).containsEntry("tran_datetime", Long.toString(NOW.toEpochMilli()));
        verify(application, never()).apply(any());
    }

    @ParameterizedTest
    @CsvSource({"0000,SUCCEEDED", "0001,PROCESSING", "0005,FAILED"})
    void transferQueryMapsDocumentedStatuses(String status, TransferOrderStatus expected) throws Exception {
        when(http.postJson(any(), any())).thenReturn(response(order(status, "100.00")));
        assertThat(strategy.queryTransferOrder(new TransferOrderQueryRequest(query(), REFERENCE, AMOUNT, NOW, "DX-1"))
                .getStatus()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"tran_flow,other", "pay_serial_no,other", "amount,99"})
    void transferQueryRejectsAnotherOrderOrAmount(String field, String value) throws Exception {
        Map<String, String> fields = order("0000", "100.00");
        fields.put(field, value);
        when(http.postJson(any(), any())).thenReturn(response(fields));
        assertThatThrownBy(() -> strategy.queryTransferOrder(
                new TransferOrderQueryRequest(query(), REFERENCE, AMOUNT, NOW, "DX-1")))
                .isInstanceOf(PaymentQueryExecutionException.class);
    }

    @Test
    void rateLimitStopsQueryBeforeIo() throws Exception {
        when(limiter.acquire(REFERENCE)).thenReturn(QueryRateLimitDecision.denied(Duration.ofSeconds(10)));
        assertThatThrownBy(() -> strategy.queryCollectionOrder(
                new CollectionOrderQueryRequest(query(), REFERENCE, AMOUNT, NOW, "DX-1")))
                .isInstanceOf(PaymentOrderQueryRateLimitedException.class);
        verify(http, never()).postJson(any(), any());
    }

    @Test
    void balanceBindsMerchantAndReadsSixDecimalAvailableAmount() throws Exception {
        when(http.postJson(any(), any())).thenReturn(response(Map.of(
                "code", "0", "merchant_no", "merchant", "amount", "12.345678", "frozen_amount", "20.00")));
        assertThat(strategy.queryMchBalance(new MchBalanceQueryRequest(query())).getAvailableAmount())
                .isEqualByComparingTo("12.345678");
    }

    @ParameterizedTest
    @CsvSource({"merchant_no,other", "amount,-1", "amount,not-a-number"})
    void invalidBalanceIsNotTreatedAsZero(String field, String value) throws Exception {
        var fields = new LinkedHashMap<>(Map.of("code", "0", "merchant_no", "merchant", "amount", "10", "frozen_amount", "0"));
        fields.put(field, value);
        when(http.postJson(any(), any())).thenReturn(response(fields));
        assertThatThrownBy(() -> strategy.queryMchBalance(new MchBalanceQueryRequest(query())))
                .isInstanceOf(PaymentQueryExecutionException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "not-money", "1.001", "100000000000000000"})
    void invalidCollectionAmountNeverReachesSettlement(String amount) throws Exception {
        var response = collectionCallback(order("0000", amount), false);
        assertThat(response.getStatus()).isEqualTo(400);
        verify(application, never()).apply(any());
    }

    @ParameterizedTest
    @CsvSource({"merchant_no,other", "tran_flow,other", "pay_serial_no,other"})
    void signedButUnboundCollectionIsRejected(String field, String value) throws Exception {
        var fields = order("0000", "95.25");
        fields.put(field, value);
        assertThat(collectionCallback(fields, false).getStatus()).isEqualTo(400);
        verify(application, never()).apply(any());
    }

    @Test
    void tamperedExtensionInvalidatesCallbackSignature() throws Exception {
        assertThat(collectionCallback(order("0000", "95.25"), true).getStatus()).isEqualTo(400);
        verify(application, never()).apply(any());
    }

    @ParameterizedTest
    @CsvSource({"0000,SUCCEEDED", "0005,FAILED"})
    void transferCallbackAppliesOnlyVerifiedFinalOutcome(String status, PaymentSubTransactionOutcome expected) throws Exception {
        when(application.apply(any())).thenReturn(new PaymentSubTransactionResult(PaymentSubTransactionStatus.APPLIED, 1L));
        var response = new MockHttpServletResponse();
        strategy.handleTransferCallback(new TransferCallbackContext(1L, new TransferCallbackConfig("merchant", SECRET),
                REFERENCE, AMOUNT, "DX-1"), callbackRequest(order(status, "100.00")), response);
        assertThat(response.getContentAsString()).isEqualTo("ok");
        ArgumentCaptor<VerifiedPaymentSubTransaction> capture = ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(application).apply(capture.capture());
        assertThat(capture.getValue().getOutcome()).isEqualTo(expected);
    }

    @Test
    void transferCallbackRejectsAmountMismatch() throws Exception {
        var response = new MockHttpServletResponse();
        strategy.handleTransferCallback(new TransferCallbackContext(1L, new TransferCallbackConfig("merchant", SECRET),
                REFERENCE, AMOUNT, "DX-1"), callbackRequest(order("0000", "99.00")), response);
        assertThat(response.getStatus()).isEqualTo(400);
        verify(application, never()).apply(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0001", "0003", "0005", "0010"})
    void nonSuccessfulCollectionOnlyRecordsLog(String status) throws Exception {
        assertThat(collectionCallback(order(status, "100"), false).getContentAsString()).isEqualTo("ok");
        verify(application, never()).apply(any());
        ArgumentCaptor<ProviderCallbackLogBo> capture = ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(logs).appendIndependent(capture.capture());
        assertThat(capture.getValue().getResult()).isEqualTo(ProviderCallbackLogResult.RECORDED);
    }

    @Test
    void logFailureDoesNotAcknowledgeSuccess() throws Exception {
        when(logs.appendIndependent(any())).thenReturn(false);
        assertThat(collectionCallback(order("0001", "100"), false).getStatus()).isEqualTo(500);
    }

    private CollectionInitiationRequest collection() {
        return new CollectionInitiationRequest(new CollectionChannelConfig("merchant", "NGN201", ENDPOINT, SECRET),
                REFERENCE, AMOUNT, NOW, URI.create("https://api.test/callback"), URI.create("https://mobile.test/#/fund"), "Deposit");
    }

    private TransferInitiationRequest transfer(String bankName) {
        return new TransferInitiationRequest(new TransferChannelConfig("merchant", "NGN201", ENDPOINT, SECRET),
                REFERENCE, AMOUNT, NOW, URI.create("https://api.test/callback"), "Withdrawal",
                new TransferRecipient("NR0090", bankName, "Ada Test", "0123456789", "234", "8012345678"));
    }

    private PaymentQueryConfig query() {
        return new PaymentQueryConfig("merchant", "NGN201", URI.create("https://provider.test/query"), SECRET);
    }

    private Map<String, String> order(String status, String amount) {
        return new LinkedHashMap<>(Map.of("code", "0", "status", status, "merchant_no", "merchant",
                "tran_flow", REFERENCE, "pay_serial_no", "DX-1", "amount", amount, "yul1", "https://cashier.test/pay#/NGN"));
    }

    private ProviderHttpResponse response(Map<String, String> fields) throws Exception {
        return ProviderHttpResponse.fromBytes(200, mapper.writeValueAsBytes(fields), "application/json");
    }

    private Map<String, String> sentFields() throws Exception {
        ArgumentCaptor<String> capture = ArgumentCaptor.forClass(String.class);
        verify(http).postJson(any(), capture.capture());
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
                new CollectionCallbackConfig("merchant", "NGN201", SECRET), REFERENCE, AMOUNT, "DX-1"), request, response);
        return response;
    }
}
