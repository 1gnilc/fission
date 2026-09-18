package com.gnilc.fission.payment.strategy.provider.suppay;

import com.gnilc.fission.payment.http.PaymentProviderTransportException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.payment.strategy.callback.CallbackResponseWriter;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackContext;
import com.gnilc.fission.payment.strategy.collection.CollectionChannelConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationResult;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryRequest;
import com.gnilc.fission.payment.strategy.query.MchBalanceQueryResult;
import com.gnilc.fission.payment.strategy.initiation.PaymentInitiationRecorder;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackExecutor;
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import com.gnilc.fission.payment.strategy.transfer.TransferChannelConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackContext;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.payment.strategy.transfer.TransferRecipient;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.exception.UnsupportedPaymentQueryException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationNotSentException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.payment.strategy.provider.mchmd5.MchMd5Signer;
import org.junit.jupiter.api.BeforeEach;
import ch.qos.logback.classic.Level;
import com.gnilc.fission.payment.PaymentLogCapture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 保留 Suppay 独立签名向量及传输特例，区分代付请求、同步响应和回调使用的密钥。 */
class SuppayPaymentChannelStrategyTest {
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2025-07-13T15:15:52Z"), ZoneOffset.UTC);
    private static final String TRANSACTION_NO = "test123456789";
    private static final String COLLECTION_SECRET =
            "synthetic-collection-secret";
    private static final String TRANSFER_SECRET =
            "synthetic-transfer-secret";

    private final PaymentProviderHttpClient httpClient =
            mock(PaymentProviderHttpClient.class);
    private final PaymentInitiationRecorder initiationRecorder =
            mock(PaymentInitiationRecorder.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PaymentSubTransactionApplication subTransactions =
            mock(PaymentSubTransactionApplication.class);
    private final ProviderCallbackLogService callbackLogService =
            mock(ProviderCallbackLogService.class);
    private SuppayPaymentChannelStrategy strategy;

    private PaymentLogCapture logs;

    @AfterEach
    void restoreLogs() {
        logs.close();
    }

    @BeforeEach
    void setUp() {
        logs = new PaymentLogCapture(Level.INFO);
        when(callbackLogService.appendIndependent(any())).thenReturn(true);
        strategy = new SuppayPaymentChannelStrategy(
                new ProviderInitiationExchange(
                        httpClient, initiationRecorder),
                httpClient,
                new MchMd5Signer(),
                objectMapper,
                subTransactions,
                new ProviderCallbackExecutor(
                        objectMapper,
                        callbackLogService,
                        new CallbackResponseWriter(),
                        CLOCK),
                CLOCK);
    }

    @Test
    void collectionInitiationAcceptsUnusedNullTradeResultWhenCodeAndMsgSucceed()
            throws Exception {
        String responseBody = """
                {
                  "sign": "4077aab6954d4711dd2fca0d628d4d14",
                  "code": "SUCCESS",
                  "tradeResult": null,
                  "msg": "success",
                  "mch_id": "test_mch_001",
                  "orderNo": "test123456789",
                  "amount": "100",
                  "orderDate": "2022-12-12 12:12:12",
                  "ptOrderNo": "pt123456789",
                  "payCode": "2001",
                  "payInfo": "https://www.baidu.com"
                }
                """;
        when(httpClient.postForm(any(), any())).thenReturn(
                response(responseBody));

        CollectionInitiationResult result = strategy.initiateCollection(
                collectionRequest());

        assertThat(result.getProviderTransactionNo())
                .isEqualTo("pt123456789");
        assertThat(result.getCheckoutUrl())
                .isEqualTo(URI.create("https://www.baidu.com"));
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(httpClient).postForm(
                eq(URI.create("https://provider.test/collection")),
                body.capture());
        assertThat(decodeForm(body.getValue())).containsExactlyInAnyOrderEntriesOf(
                Map.of(
                        "mch_id", "test_mch_001",
                        "notifyUrl", "http://www.baidu.com",
                        "orderNo", TRANSACTION_NO,
                        "payCode", "2001",
                        "amount", "100",
                        "sign", "d455b6b90fbcb7391f881ce0df817247"));
    }

    /** 固定两把不同密钥的向量，防止将 Suppay 同步响应的代收密钥规则误改为请求或回调规则。 */
    @Test
    void transferInitiationSignsRequestWithTransferSecretAndVerifiesResponseWithCollectionSecret()
            throws Exception {
        String responseBody = """
                {
                  "sign": "18621013060d02124ae4612f2f88d347",
                  "code": "SUCCESS",
                  "mchId": "test_mch_001",
                  "orderNo": "test123456",
                  "amount": "100",
                  "applyDate": "2022-12-12 12:12:12",
                  "ptOrderNo": "pt123456789",
                  "payCode": "2001",
                  "tradeResult": "0",
                  "msg": null
                }
                """;
        when(httpClient.postForm(any(), any())).thenReturn(
                response(responseBody));

        TransferInitiationResult result = strategy.initiateTransfer(
                transferRequest());

        assertThat(result.getProviderTransactionNo())
                .isEqualTo("pt123456789");
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(httpClient).postForm(
                eq(URI.create("https://provider.test/transfer")),
                body.capture());
        assertThat(decodeForm(body.getValue())).containsExactlyInAnyOrderEntriesOf(
                Map.of(
                        "mchId", "test_mch_001",
                        "orderNo", "test123456",
                        "payCode", "2001",
                        "amount", "100",
                        "bankCode", "044",
                        "accountNo", "123456789",
                        "payeeName", "Test User",
                        "notifyUrl", "http://www.baidu.com",
                        "sign", "43a107536faefe7a12c126d504829704"));
    }

    @Test
    void transferInitiationIncludesStringNullMessageInCollectionSecretVerification()
            throws Exception {
        String responseBody = """
                {
                  "code": "SUCCESS",
                  "msg": "null",
                  "mchId": "test_mch_001",
                  "payCode": "2001",
                  "amount": "100",
                  "orderNo": "test123456",
                  "applyDate": "2022-12-12 12:12:12",
                  "ptOrderNo": "pt123456789",
                  "tradeResult": "0",
                  "sign": "fbaa295c1d049e14715ce95d00ad1be6"
                }
                """;
        when(httpClient.postForm(any(), any())).thenReturn(
                response(responseBody));

        TransferInitiationResult result = strategy.initiateTransfer(
                transferRequest());

        assertThat(result.getProviderTransactionNo())
                .isEqualTo("pt123456789");
    }

    @Test
    void transferInitiationDoesNotUseTransferSecretForResponseVerification()
            throws Exception {
        Map<String, String> fields = transferResponseFields();
        sign(fields, TRANSFER_SECRET);
        when(httpClient.postForm(any(), any())).thenReturn(response(fields));

        assertThatThrownBy(() -> strategy.initiateTransfer(
                transferRequest()))
                .isInstanceOf(PaymentInitiationUncertainException.class)
                .hasRootCauseMessage("SIGNATURE_INVALID");
        assertThat(logs.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                .contains("operation=TRANSFER", "phase=RESPONSE_VERIFY", "SIGNATURE_INVALID", "outcome=UNCERTAIN"));
        assertThat(logs.messages()).doesNotContain(COLLECTION_SECRET, TRANSFER_SECRET);

    }

    @Test
    void bothOrderQueriesAreUnsupportedBeforeProviderIo() {
        assertThatThrownBy(() -> strategy.queryCollectionOrder(
                new CollectionOrderQueryRequest(
                        null,
                        TRANSACTION_NO,
                        BigDecimal.TEN,
                        CLOCK.instant(),
                        null)))
                .isInstanceOf(UnsupportedPaymentQueryException.class);
        assertThatThrownBy(() -> strategy.queryTransferOrder(
                new TransferOrderQueryRequest(
                        null,
                        TRANSACTION_NO,
                        BigDecimal.TEN,
                        CLOCK.instant(),
                        null)))
                .isInstanceOf(UnsupportedPaymentQueryException.class);

        verifyNoInteractions(httpClient);
    }

    @Test
    void balanceQueryUsesDocumentedVectorsAndReturnsOnlyAvailableBalance()
            throws Exception {
        String responseBody = """
                {
                  "code": "SUCCESS",
                  "msg": "success",
                  "mch_id": "test_mch_001",
                  "balance": "1000.00",
                  "sign": "cea1596d5191b772915cebb533c5455f"
                }
                """;
        when(httpClient.postForm(any(), any())).thenReturn(
                response(responseBody));

        MchBalanceQueryResult result = strategy.queryMchBalance(
                new MchBalanceQueryRequest(99L, new PaymentQueryConfig(
                        "test_mch_001",
                        "2001",
                        URI.create("https://provider.test/balance"),
                        "synthetic-balance-query-secret")));

        assertThat(logs.messages()).contains("paymentChannelId=99", "queryResult=SUCCEEDED");
        assertThat(result.getTotalAmount()).isNull();
        assertThat(result.getFrozenAmount()).isNull();
        assertThat(result.getAvailableAmount())
                .isEqualByComparingTo("1000.00");
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(httpClient).postForm(
                eq(URI.create("https://provider.test/balance")),
                body.capture());
        assertThat(decodeForm(body.getValue())).containsExactlyInAnyOrderEntriesOf(
                Map.of(
                        "mch_id", "test_mch_001",
                        "querydate", "2025-07-13 15:15:52",
                        "sign", "bdcc3e4a55884ba486d8b7ac6e767384"));
    }

    @Test
    void collectionCallbackAcceptsTheDocumentedVectorAsFullCollection()
            throws Exception {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("OrderNo", "test123456789");
        fields.put("mch_id", "test_mch_001");
        fields.put("orderAmount", "100.00");
        fields.put("orderDate", "2022-12-12 12:12:12");
        fields.put("ptOrderNo", "pt123456789");
        fields.put("tradeResult", "1");
        fields.put("sign", "edc3f951bf45c282087cb6a72ad2e6d5");
        MockHttpServletRequest request = formRequest(fields);
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(subTransactions.apply(any())).thenReturn(applied());

        strategy.handleCollectionCallback(
                new CollectionCallbackContext(
                        77L,
                        new CollectionCallbackConfig(
                                "test_mch_001", COLLECTION_SECRET),
                        TRANSACTION_NO,
                        new BigDecimal("100.00"),
                        "pt123456789"),
                request,
                response);

        ArgumentCaptor<VerifiedPaymentSubTransaction> callback =
                ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(subTransactions).apply(callback.capture());
        assertThat(callback.getValue().getTransactionNo())
                .isEqualTo(TRANSACTION_NO);
        assertThat(callback.getValue().getProviderTransactionNo())
                .isEqualTo("pt123456789");
        assertThat(callback.getValue().getProviderAmount())
                .isEqualByComparingTo("100.00");
        assertThat(callback.getValue().getPaymentType())
                .isEqualTo(PaymentSubTransactionType.INITIAL);
        assertThat(callback.getValue().getOutcome())
                .isEqualTo(PaymentSubTransactionOutcome.SUCCEEDED);
    }

    @Test
    void collectionCallbackBindsThousandsFormattedAmountAfterRawValueVerification()
            throws Exception {
        Map<String, String> fields = collectionCallbackFields();
        fields.put("orderAmount", "3,000.00");
        sign(fields, COLLECTION_SECRET);
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(subTransactions.apply(any())).thenReturn(applied());

        strategy.handleCollectionCallback(
                new CollectionCallbackContext(
                        77L,
                        new CollectionCallbackConfig(
                                "test_mch_001", COLLECTION_SECRET),
                        TRANSACTION_NO,
                        new BigDecimal("3000.00"),
                        "pt123456789"),
                formRequest(fields),
                response);

        ArgumentCaptor<VerifiedPaymentSubTransaction> callback =
                ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(subTransactions).apply(callback.capture());
        assertThat(callback.getValue().getProviderAmount())
                .isEqualByComparingTo("3000.00");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "30,00.00",
            "3,,000.00",
            "3,000.000",
            "-3,000.00"
    })
    void collectionCallbackRejectsMalformedThousandsGrouping(
            String orderAmount) throws Exception {
        Map<String, String> fields = collectionCallbackFields();
        fields.put("orderAmount", orderAmount);
        sign(fields, COLLECTION_SECRET);
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.handleCollectionCallback(
                collectionCallbackContext(),
                formRequest(fields),
                response);

        verifyNoInteractions(subTransactions);
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).isEqualTo("failure");
    }

    @Test
    void transferCallbackAcceptsTheDocumentedVectorAndExcludesMessage()
            throws Exception {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("OrderNo", "test123456");
        fields.put("amount", "100");
        fields.put("mchId", "test_mch_001");
        fields.put("orderDate", "2022-12-12 12:12:12");
        fields.put("ptOrderNo", "pt123456789");
        fields.put("respCode", "SUCCESS");
        fields.put("tradeResult", "1");
        fields.put("message", "success");
        fields.put("sign", "5485351118b14646910fe1b2b788938f");
        MockHttpServletRequest request = formRequest(fields);
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(subTransactions.apply(any())).thenReturn(applied());

        strategy.handleTransferCallback(
                new TransferCallbackContext(
                        78L,
                        new TransferCallbackConfig(
                                "test_mch_001", TRANSFER_SECRET),
                        "test123456",
                        new BigDecimal("100.00"),
                        "pt123456789"),
                request,
                response);

        ArgumentCaptor<VerifiedPaymentSubTransaction> callback =
                ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(subTransactions).apply(callback.capture());
        assertThat(callback.getValue().getTransactionNo())
                .isEqualTo("test123456");
        assertThat(callback.getValue().getProviderTransactionNo())
                .isEqualTo("pt123456789");
        assertThat(callback.getValue().getProviderAmount())
                .isEqualByComparingTo("100");
        assertThat(callback.getValue().getOutcome())
                .isEqualTo(PaymentSubTransactionOutcome.SUCCEEDED);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).isEqualTo("success");
    }

    @Test
    void transferCallbackDoesNotUseTheCollectionSecret()
            throws Exception {
        Map<String, String> fields = transferCallbackFields();
        Map<String, String> signedFields = new LinkedHashMap<>(fields);
        signedFields.remove("message");
        fields.put("sign", new MchMd5Signer().sign(
                signedFields, COLLECTION_SECRET));
        MockHttpServletResponse response = new MockHttpServletResponse();

        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            strategy.handleTransferCallback(
                    transferCallbackContext(),
                    formRequest(fields),
                    response);
            assertThat(capture.messages()).contains("phase=SIGNATURE_VERIFY", "transactionNo=")
                    .doesNotContain(fields.get("sign"), TRANSFER_SECRET);
        }

        verifyNoInteractions(subTransactions);
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).isEqualTo("failure");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "test",
            "Test-User",
            "Test  User",
            " TestUser",
            "TestUser1"
    })
    void invalidPayeeNameFailsBeforeProviderIo(String payeeName) {
        assertThatThrownBy(() -> strategy.initiateTransfer(
                transferRequest(new BigDecimal("100.00"), payeeName)))
                .isInstanceOf(PaymentInitiationNotSentException.class);

        verifyNoInteractions(httpClient);
    }

    @Test
    void collectionCodeFailIsUncertainWithoutTrustingUnsignedFields()
            throws Exception {
        when(httpClient.postForm(any(), any())).thenReturn(response("""
                {"code":"FAIL","msg":"pending"}
                """));

        assertThatThrownBy(() -> strategy.initiateCollection(
                collectionRequest()))
                .isInstanceOf(PaymentInitiationUncertainException.class);
        assertThat(logs.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                .contains("provider=SUPPAY", "phase=PROVIDER_CODE_CHECK", "providerCode=FAIL",
                        "providerReason=pending", "outcome=UNCERTAIN", TRANSACTION_NO));

    }

    @Test
    void signedAndBoundCollectionFailureMessageIsRejected() throws Exception {
        Map<String, String> fields = collectionResponseFields();
        fields.put("msg", "order failed");
        sign(fields, COLLECTION_SECRET);
        when(httpClient.postForm(any(), any())).thenReturn(response(fields));

        assertThatThrownBy(() -> strategy.initiateCollection(
                collectionRequest()))
                .isInstanceOf(PaymentInitiationRejectedException.class);
        assertThat(logs.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                .contains("phase=PROVIDER_RESULT", "providerReason=order failed", "outcome=REJECTED"));

    }

    @Test
    void nonzeroTransferInitiationStatusIsUncertain() throws Exception {
        Map<String, String> fields = transferResponseFields();
        fields.put("tradeResult", "1");
        sign(fields, COLLECTION_SECRET);
        when(httpClient.postForm(any(), any())).thenReturn(response(fields));

        assertThatThrownBy(() -> strategy.initiateTransfer(transferRequest()))
                .isInstanceOf(PaymentInitiationUncertainException.class);
    }

    @ParameterizedTest
    @CsvSource({
            "mch_id,other-merchant",
            "orderNo,other-order",
            "payCode,9999",
            "amount,101"
    })
    void signedCollectionBindingMismatchIsUncertain(
            String field,
            String mismatchedValue) throws Exception {
        Map<String, String> fields = collectionResponseFields();
        fields.put(field, mismatchedValue);
        sign(fields, COLLECTION_SECRET);
        when(httpClient.postForm(any(), any())).thenReturn(response(fields));

        assertThatThrownBy(() -> strategy.initiateCollection(
                collectionRequest()))
                .isInstanceOf(PaymentInitiationUncertainException.class);
    }

    @Test
    void signedCollectionResponseWithoutOrderDateIsUncertain()
            throws Exception {
        Map<String, String> fields = collectionResponseFields();
        fields.remove("orderDate");
        sign(fields, COLLECTION_SECRET);
        when(httpClient.postForm(any(), any())).thenReturn(response(fields));

        assertThatThrownBy(() -> strategy.initiateCollection(
                collectionRequest()))
                .isInstanceOf(PaymentInitiationUncertainException.class);
    }

    @Test
    void invalidResponseSignatureIsUncertain() throws Exception {
        Map<String, String> fields = collectionResponseFields();
        fields.put("sign", "00000000000000000000000000000000");
        when(httpClient.postForm(any(), any())).thenReturn(response(fields));

        assertThatThrownBy(() -> strategy.initiateCollection(
                collectionRequest()))
                .isInstanceOf(PaymentInitiationUncertainException.class);
    }

    @Test
    void transferFailureCallbackMapsToFailedOutcome() throws Exception {
        Map<String, String> fields = transferCallbackFields();
        fields.put("tradeResult", "2");
        fields.put("message", "bank rejected");
        signTransferCallback(fields);
        when(subTransactions.apply(any())).thenReturn(applied());
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.handleTransferCallback(
                transferCallbackContext(),
                formRequest(fields),
                response);

        ArgumentCaptor<VerifiedPaymentSubTransaction> callback =
                ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(subTransactions).apply(callback.capture());
        assertThat(callback.getValue().getOutcome())
                .isEqualTo(PaymentSubTransactionOutcome.FAILED);
    }

    @Test
    void jsonCallbackIsInvalidAndDoesNotReachBusinessProcessor()
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContentType("application/json");
        request.setContent(objectMapper.writeValueAsBytes(
                collectionCallbackFields()));
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.handleCollectionCallback(
                collectionCallbackContext(), request, response);

        verifyNoInteractions(subTransactions);
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).isEqualTo("failure");
        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getResult())
                .isEqualTo(ProviderCallbackLogResult.INVALID);
    }

    @Test
    void getCallbackIsInvalidEvenWhenFormFieldsAreValid() throws Exception {
        MockHttpServletRequest request = formRequest(
                collectionCallbackFields());
        request.setMethod("GET");
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.handleCollectionCallback(
                collectionCallbackContext(), request, response);

        verifyNoInteractions(subTransactions);
        assertThat(response.getStatus()).isEqualTo(400);
        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getMessage())
                .isEqualTo("Suppay Callback HTTP method must be POST");
    }

    @ParameterizedTest
    @ValueSource(strings = {"merchant", "order", "amount", "providerOrder"})
    void callbackBindingMismatchIsInvalid(String mismatch) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        CollectionCallbackContext context = new CollectionCallbackContext(
                77L,
                new CollectionCallbackConfig(
                        "merchant".equals(mismatch)
                                ? "other-merchant" : "test_mch_001",
                        COLLECTION_SECRET),
                "order".equals(mismatch) ? "other-order" : TRANSACTION_NO,
                "amount".equals(mismatch)
                        ? new BigDecimal("101.00")
                        : new BigDecimal("100.00"),
                "providerOrder".equals(mismatch)
                        ? "other-provider-order" : "pt123456789");

        try (PaymentLogCapture capture = new PaymentLogCapture(Level.INFO)) {
            strategy.handleCollectionCallback(
                    context,
                    formRequest(collectionCallbackFields()),
                    response);
            assertThat(capture.messages(Level.WARN)).anySatisfy(message -> assertThat(message)
                    .contains("phase=FIELD_BINDING", "reason="));
            assertThat(capture.messages()).doesNotContain(COLLECTION_SECRET);
        }

        verifyNoInteractions(subTransactions);
        assertThat(response.getStatus()).isEqualTo(400);
    }

    @ParameterizedTest
    @ValueSource(strings = {"HTTP_STATUS", "PROVIDER_RESULT", "RESPONSE_VERIFY", "HTTP_EXCHANGE"})
    void balanceQueryFailuresCarryChannelIdentityAndSpecificReason(String phase) throws Exception {
        String body = phase.equals("PROVIDER_RESULT")
                ? "{\"code\":\"DENIED\",\"msg\":\"Query denied secret=private-key\"}"
                : "{\"code\":\"SUCCESS\",\"mch_id\":\"test_mch_001\",\"balance\":\"1000.00\",\"sign\":\"private-signature\"}";
        when(httpClient.postForm(any(), any())).thenReturn(ProviderHttpResponse.fromBytes(
                phase.equals("HTTP_STATUS") ? 503 : 200, body.getBytes(StandardCharsets.UTF_8), "application/json"));
        if (phase.equals("HTTP_EXCHANGE")) when(httpClient.postForm(any(), any()))
                .thenThrow(new PaymentProviderTransportException("connection timed out secret=private-key"));
        assertThatThrownBy(() -> strategy.queryMchBalance(new MchBalanceQueryRequest(99L,
                new PaymentQueryConfig("test_mch_001", "2001", URI.create("https://provider.test/balance"), "synthetic-balance-query-secret"))))
                .isInstanceOf(PaymentQueryExecutionException.class);
        assertThat(logs.messages(phase.equals("HTTP_EXCHANGE") ? Level.ERROR : Level.WARN))
                .anySatisfy(message -> assertThat(message).contains("paymentChannelId=99", "phase=" + phase));
        assertThat(logs.messages()).doesNotContain("private-key", "private-signature", "synthetic-balance-query-secret");
        if (phase.equals("PROVIDER_RESULT")) assertThat(logs.messages()).contains(
                "responseVerified=false", "providerCode=DENIED", "providerReason=Query denied");
        if (phase.equals("HTTP_STATUS")) assertThat(logs.messages()).contains("httpStatus=503", "not successful: 503");
    }

    private CollectionInitiationRequest collectionRequest() {
        return collectionRequest(new BigDecimal("100.00"));
    }

    private CollectionInitiationRequest collectionRequest(BigDecimal amount) {
        return new CollectionInitiationRequest(
                new CollectionChannelConfig(
                        "test_mch_001",
                        "2001",
                        URI.create("https://provider.test/collection"),
                        COLLECTION_SECRET),
                TRANSACTION_NO,
                amount,
                Instant.parse("2022-12-12T12:12:12Z"),
                URI.create("http://www.baidu.com"),
                URI.create("https://merchant.test/deposit"),
                "Deposit " + TRANSACTION_NO);
    }

    private TransferInitiationRequest transferRequest() {
        return transferRequest(new BigDecimal("100.00"), "Test User");
    }

    private TransferInitiationRequest transferRequest(
            BigDecimal amount,
            String payeeName) {
        return new TransferInitiationRequest(
                new TransferChannelConfig(
                        "test_mch_001",
                        "2001",
                        URI.create("https://provider.test/transfer"),
                        TRANSFER_SECRET,
                        COLLECTION_SECRET),
                "test123456",
                amount,
                Instant.parse("2022-12-12T12:12:12Z"),
                URI.create("http://www.baidu.com"),
                "Withdrawal test123456",
                new TransferRecipient("044", payeeName, "123456789"));
    }

    private Map<String, String> collectionResponseFields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("code", "SUCCESS");
        fields.put("tradeResult", "1");
        fields.put("msg", "success");
        fields.put("mch_id", "test_mch_001");
        fields.put("orderNo", TRANSACTION_NO);
        fields.put("amount", "100");
        fields.put("orderDate", "2022-12-12 12:12:12");
        fields.put("ptOrderNo", "pt123456789");
        fields.put("payCode", "2001");
        fields.put("payInfo", "https://www.baidu.com");
        return fields;
    }

    private Map<String, String> transferResponseFields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("code", "SUCCESS");
        fields.put("mchId", "test_mch_001");
        fields.put("orderNo", "test123456");
        fields.put("amount", "100");
        fields.put("applyDate", "2022-12-12 12:12:12");
        fields.put("ptOrderNo", "pt123456789");
        fields.put("payCode", "2001");
        fields.put("tradeResult", "0");
        fields.put("msg", null);
        return fields;
    }

    private Map<String, String> collectionCallbackFields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("OrderNo", TRANSACTION_NO);
        fields.put("mch_id", "test_mch_001");
        fields.put("orderAmount", "100.00");
        fields.put("orderDate", "2022-12-12 12:12:12");
        fields.put("ptOrderNo", "pt123456789");
        fields.put("tradeResult", "1");
        fields.put("sign", "edc3f951bf45c282087cb6a72ad2e6d5");
        return fields;
    }

    private CollectionCallbackContext collectionCallbackContext() {
        return new CollectionCallbackContext(
                77L,
                new CollectionCallbackConfig(
                        "test_mch_001", COLLECTION_SECRET),
                TRANSACTION_NO,
                new BigDecimal("100.00"),
                "pt123456789");
    }

    private Map<String, String> transferCallbackFields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("OrderNo", "test123456");
        fields.put("amount", "100");
        fields.put("mchId", "test_mch_001");
        fields.put("orderDate", "2022-12-12 12:12:12");
        fields.put("ptOrderNo", "pt123456789");
        fields.put("respCode", "SUCCESS");
        fields.put("tradeResult", "1");
        fields.put("message", "success");
        fields.put("sign", "5485351118b14646910fe1b2b788938f");
        return fields;
    }

    private TransferCallbackContext transferCallbackContext() {
        return new TransferCallbackContext(
                78L,
                new TransferCallbackConfig(
                        "test_mch_001", TRANSFER_SECRET),
                "test123456",
                new BigDecimal("100.00"),
                "pt123456789");
    }

    private void sign(Map<String, String> fields, String secret) {
        fields.put("sign", new MchMd5Signer().sign(fields, secret));
    }

    private void signTransferCallback(Map<String, String> fields) {
        Map<String, String> signedFields = new LinkedHashMap<>(fields);
        signedFields.remove("message");
        fields.put("sign", new MchMd5Signer().sign(
                signedFields, TRANSFER_SECRET));
    }

    private ProviderHttpResponse response(String body) throws Exception {
        return ProviderHttpResponse.fromBytes(
                200,
                body.getBytes(StandardCharsets.UTF_8),
                "application/json");
    }

    private ProviderHttpResponse response(Map<String, String> fields)
            throws Exception {
        return response(objectMapper.writeValueAsString(fields));
    }

    private MockHttpServletRequest formRequest(Map<String, String> fields) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContentType(
                "application/x-www-form-urlencoded; charset=UTF-8");
        fields.forEach(request::addParameter);
        return request;
    }

    private Map<String, String> decodeForm(String body) {
        Map<String, String> result = new LinkedHashMap<>();
        for (String pair : body.split("&")) {
            int separator = pair.indexOf('=');
            result.put(
                    URLDecoder.decode(
                            pair.substring(0, separator),
                            StandardCharsets.UTF_8),
                    URLDecoder.decode(
                            pair.substring(separator + 1),
                            StandardCharsets.UTF_8));
        }
        return result;
    }

    private PaymentSubTransactionResult applied() {
        return new PaymentSubTransactionResult(
                PaymentSubTransactionStatus.APPLIED, 88L);
    }

}
