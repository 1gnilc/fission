package com.gnilc.fission.payment.strategy.provider.mchmd5;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

    @BeforeEach
    void setUp() {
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
    }

    @Test
    void verifiedTransferFailureIsRejected() throws Exception {
        when(httpClient.postForm(any(), any())).thenReturn(response(
                signedTransferResponse("2")));

        assertThatThrownBy(() -> strategy.initiateTransfer(
                transferRequest(BigDecimal.TEN)))
                .isInstanceOf(PaymentInitiationRejectedException.class);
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

        strategy.handleCollectionCallback(
                collectionCallbackContext(),
                formRequest(fields),
                new MockHttpServletResponse());

        verify(subTransactions, never()).apply(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"9.50", "12.00"})
    void collectionCallbackPassesActualAmountIndependentlyOfOriginalAmount(String paid) throws Exception {
        Map<String, String> fields = signedCollectionCallback();
        fields.put("amount", paid);
        fields.put("sign", signer.sign(fields, SECRET));
        when(subTransactions.apply(any())).thenReturn(
                new PaymentSubTransactionResult(PaymentSubTransactionStatus.APPLIED, 1L));
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.handleCollectionCallback(collectionCallbackContext(), formRequest(fields), response);

        ArgumentCaptor<VerifiedPaymentSubTransaction> command =
                ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(subTransactions).apply(command.capture());
        assertThat(command.getValue().getAmount()).isEqualByComparingTo(paid);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).isEqualTo("success");
    }

    @Test
    void collectionCallbackStillRejectsMismatchedOriginalAmount() throws Exception {
        Map<String, String> fields = signedCollectionCallback();
        fields.put("oriAmount", "11.00");
        fields.put("sign", signer.sign(fields, SECRET));
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.handleCollectionCallback(collectionCallbackContext(), formRequest(fields), response);

        verifyNoInteractions(subTransactions);
        assertThat(response.getStatus()).isEqualTo(400);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "invalid", "0.0000001", "100000000000000000"})
    void collectionCallbackRejectsInvalidActualAmountBeforeApplication(String paid) throws Exception {
        Map<String, String> fields = signedCollectionCallback();
        fields.put("amount", paid);
        fields.put("sign", signer.sign(fields, SECRET));
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.handleCollectionCallback(collectionCallbackContext(), formRequest(fields), response);

        verifyNoInteractions(subTransactions);
        assertThat(response.getStatus()).isEqualTo(400);
    }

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
                        new CollectionCallbackConfig("merchant-1", null, SECRET),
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

    @Test
    void transferOrderQueryUsesTheDocumentedMchTransferIdField()
            throws Exception {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("respCode", "SUCCESS");
        fields.put("mchId", "merchant-1");
        fields.put("mchTransferId", TRANSACTION_NO);
        fields.put("transferAmount", "10");
        fields.put("applyDate", "2026-08-18 01:02:03");
        fields.put("tradeNo", "provider-1");
        fields.put("tradeResult", "4");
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

        assertThat(result.getStatus()).isEqualTo(TransferOrderStatus.PROCESSING);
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
                new MchBalanceQueryRequest(new PaymentQueryConfig(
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
                .hasMessage("MchMd5 Provider HTTP status is not successful");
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
                new CollectionCallbackConfig("merchant-1", null, SECRET),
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
                        "NGR044", "Test Bank", "Synthetic Recipient", "0000000000", "234", "8012345678"));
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
