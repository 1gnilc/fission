package com.gnilc.fission.payment.strategy.provider.nekpay;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackContext;
import com.gnilc.fission.payment.strategy.collection.CollectionChannelConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationResult;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryResult;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderStatus;
import com.gnilc.fission.payment.strategy.callback.CallbackResponseWriter;
import com.gnilc.fission.payment.strategy.initiation.PaymentInitiationRecorder;
import com.gnilc.fission.payment.strategy.query.PaymentOrderQueryRateLimiter;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.query.QueryRateLimitDecision;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackExecutor;
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackContext;
import com.gnilc.fission.payment.strategy.transfer.TransferChannelConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferInitiationResult;
import com.gnilc.fission.payment.strategy.transfer.TransferRecipient;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationRejectedException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.payment.strategy.exception.UnsupportedPaymentQueryException;
import com.gnilc.fission.payment.strategy.provider.mchmd5.MchMd5Signer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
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
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class NekPayPaymentChannelStrategyTest {
    private static final Instant INITIATED_AT =
            Instant.parse("2026-08-18T01:02:03Z");
    private static final String TRANSACTION_NO =
            "PT20260818010203000000000";
    private static final String SECRET = "test-secret";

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
    private NekPayPaymentChannelStrategy strategy;

    @BeforeEach
    void setUp() {
        when(orderQueryRateLimiter.acquire(any()))
                .thenReturn(QueryRateLimitDecision.allowed());
        when(callbackLogService.appendIndependent(any())).thenReturn(true);
        strategy = new NekPayPaymentChannelStrategy(
                new ProviderInitiationExchange(
                        httpClient, initiationRecorder),
                httpClient,
                orderQueryRateLimiter,
                signer,
                objectMapper,
                subTransactions,
                new ProviderCallbackExecutor(
                        objectMapper,
                        callbackLogService,
                        new CallbackResponseWriter(),
                        Clock.fixed(INITIATED_AT, ZoneOffset.UTC)),
                Clock.fixed(INITIATED_AT, ZoneOffset.UTC));
    }

    @Test
    void collectionInitiationUsesNekPayBankCodeAndAuditsBeforeProcessing()
            throws Exception {
        when(httpClient.postForm(any(), any())).thenReturn(response(
                signedCollectionResponse("1")));

        CollectionInitiationResult result = strategy.initiateCollection(
                collectionRequest());

        assertThat(result.getProviderTransactionNo()).isEqualTo("provider-1");
        assertThat(result.getCheckoutUrl()).isEqualTo(
                URI.create("https://checkout.test/order/provider-1"));
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(httpClient).postForm(
                eq(URI.create("https://provider.test/collection")),
                body.capture());
        assertThat(decodeForm(body.getValue()))
                .containsEntry("bank_code", "NGR044")
                .containsEntry("trade_amount", "10.00")
                .containsEntry("sign_type", "MD5");
        InOrder order = inOrder(initiationRecorder, httpClient);
        order.verify(initiationRecorder)
                .recordRequest(TRANSACTION_NO, body.getValue());
        order.verify(httpClient).postForm(any(), any());
        order.verify(initiationRecorder)
                .recordResponse(eq(TRANSACTION_NO), any());
    }

    @Test
    void collectionInitiationAcceptsAnEndpointWithAFragment()
            throws Exception {
        when(httpClient.postForm(any(), any())).thenReturn(response(
                signedCollectionResponse("1")));
        CollectionInitiationRequest request = new CollectionInitiationRequest(
                new CollectionChannelConfig(
                        "merchant-1",
                        "520",
                        URI.create(
                                "https://provider.test/collection#/route"),
                        SECRET),
                TRANSACTION_NO,
                BigDecimal.TEN,
                INITIATED_AT,
                URI.create("http://localhost:8080/callback#route"),
                URI.create("http://localhost:6088/#/fund/deposit"),
                "Deposit " + TRANSACTION_NO);

        CollectionInitiationResult result =
                strategy.initiateCollection(request);

        assertThat(result.getProviderTransactionNo()).isEqualTo("provider-1");
        verify(httpClient).postForm(
                eq(URI.create(
                        "https://provider.test/collection#/route")),
                any());
    }

    @Test
    void transferRespCodeFailIsUncertain() throws Exception {
        when(httpClient.postForm(any(), any())).thenReturn(response(Map.of(
                "respCode", "FAIL",
                "errorMsg", "Provider result is pending")));

        assertThatThrownBy(() -> strategy.initiateTransfer(transferRequest()))
                .isInstanceOf(PaymentInitiationUncertainException.class);
    }

    @Test
    void transferAmountReachesNekPayAsAnInteger() throws Exception {
        when(httpClient.postForm(any(), any())).thenReturn(response(
                signedTransferResponse("4")));

        strategy.initiateTransfer(transferRequest());

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(httpClient).postForm(any(), body.capture());
        assertThat(decodeForm(body.getValue()))
                .containsEntry("transfer_amount", "10");
    }

    @Test
    void verifiedTransferFailureIsRejected() throws Exception {
        when(httpClient.postForm(any(), any())).thenReturn(response(
                signedTransferResponse("2")));

        assertThatThrownBy(() -> strategy.initiateTransfer(transferRequest()))
                .isInstanceOf(PaymentInitiationRejectedException.class);
    }

    @Test
    void verifiedTransferProcessingReturnsSuccessOnlyResult() throws Exception {
        when(httpClient.postForm(any(), any())).thenReturn(response(
                signedTransferResponse("4")));

        TransferInitiationResult result = strategy.initiateTransfer(
                transferRequest());

        assertThat(result.getProviderTransactionNo()).isEqualTo("provider-1");
    }

    @Test
    void collectionOrderQueryReturnsVerifiedProviderFact() throws Exception {
        Map<String, String> response = new LinkedHashMap<>();
        response.put("respCode", "SUCCESS");
        response.put("tradeMsg", "success");
        response.put("tradeResult", "0");
        response.put("mchId", "merchant-1");
        response.put("mchOrderNo", TRANSACTION_NO);
        response.put("oriAmount", "10.00");
        response.put("tradeAmount", "0.00");
        response.put("orderDate", "2026-08-18 01:02:03");
        response.put("orderNo", "provider-1");
        response.put("signType", "MD5");
        response.put("sign", signer.sign(response, SECRET));
        when(httpClient.postForm(any(), any())).thenReturn(response(response));

        CollectionOrderQueryResult result = strategy.queryCollectionOrder(
                new CollectionOrderQueryRequest(
                        new PaymentQueryConfig(
                                "merchant-1",
                                "520",
                                URI.create(
                                        "https://query.example.test/custom-collection-status"),
                                SECRET),
                        TRANSACTION_NO,
                        new BigDecimal("10.00"),
                        INITIATED_AT,
                        "provider-1"));

        assertThat(result.getStatus()).isEqualTo(CollectionOrderStatus.UNPAID);
        assertThat(result.getPaidAmount()).isEqualByComparingTo("0.00");
        verify(httpClient).postForm(
                eq(URI.create(
                        "https://query.example.test/custom-collection-status")),
                any());
        verify(orderQueryRateLimiter).acquire(TRANSACTION_NO);
    }

    @Test
    void collectionOrderQueryWithoutCapabilityIsUnsupportedBeforeRateLimitAndIo() {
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
    void transferCallbackNormalizesNekPayRejectionToFailedOutcome()
            throws Exception {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("respCode", "SUCCESS");
        fields.put("version", "1.0");
        fields.put("merNo", "merchant-1");
        fields.put("merTransferId", TRANSACTION_NO);
        fields.put("transferAmount", "10.00");
        fields.put("tradeNo", "provider-1");
        fields.put("tradeResult", "3");
        fields.put("signType", "MD5");
        fields.put("sign", signer.sign(fields, SECRET));
        MockHttpServletRequest request = formRequest(fields);
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(subTransactions.apply(any())).thenReturn(applied());

        strategy.handleTransferCallback(
                new TransferCallbackContext(
                        77L,
                        new TransferCallbackConfig("merchant-1", SECRET),
                        TRANSACTION_NO,
                        BigDecimal.TEN,
                        "provider-1"),
                request,
                response);

        ArgumentCaptor<VerifiedPaymentSubTransaction> callback =
                ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(subTransactions).apply(callback.capture());
        assertThat(callback.getValue().getOutcome())
                .isEqualTo(PaymentSubTransactionOutcome.FAILED);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).isEqualTo("success");
        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getResult())
                .isEqualTo(ProviderCallbackLogResult.APPLIED);
        assertThat(log.getValue().getPayload())
                .contains("sign=%5BREDACTED%5D")
                .doesNotContain(fields.get("sign"));
    }

    @Test
    void invalidCallbackIsLoggedOnceAndReturnsBadRequest() throws Exception {
        Map<String, String> fields = signedCollectionCallback();
        fields.put("sign", "invalid-signature");
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.handleCollectionCallback(
                collectionCallbackContext(),
                formRequest(fields),
                response);

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentAsString()).isEqualTo("failure");
        verify(subTransactions, never()).apply(any());
        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getResult())
                .isEqualTo(ProviderCallbackLogResult.INVALID);
        assertThat(log.getValue().getPayload())
                .doesNotContain("invalid-signature");
    }

    @Test
    void missingSubTransactionResultIsPreciseInTheCallbackLog()
            throws Exception {
        when(subTransactions.apply(any())).thenReturn(null);

        strategy.handleCollectionCallback(
                collectionCallbackContext(),
                formRequest(signedCollectionCallback()),
                new MockHttpServletResponse());

        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getMessage())
                .isEqualTo("Payment Sub-Transaction Result is missing");
    }

    @Test
    void missingSubTransactionStatusIsPreciseInTheCallbackLog()
            throws Exception {
        when(subTransactions.apply(any())).thenReturn(
                new PaymentSubTransactionResult(null, null));

        strategy.handleCollectionCallback(
                collectionCallbackContext(),
                formRequest(signedCollectionCallback()),
                new MockHttpServletResponse());

        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getMessage())
                .isEqualTo("Payment Sub-Transaction Result Status is missing");
    }

    @Test
    void callbackProcessorFailureDoesNotEscapeAndReturnsServerError()
            throws Exception {
        when(subTransactions.apply(any()))
                .thenThrow(new IllegalStateException("database unavailable"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.handleCollectionCallback(
                collectionCallbackContext(),
                formRequest(signedCollectionCallback()),
                response);

        assertThat(response.getStatus()).isEqualTo(500);
        assertThat(response.getContentAsString()).isEqualTo("failure");
        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getResult())
                .isEqualTo(ProviderCallbackLogResult.PROCESSING_FAILED);
    }

    @Test
    void callbackLogFailureReturnsServerErrorWithoutSecondAppend()
            throws Exception {
        when(subTransactions.apply(any())).thenReturn(applied());
        when(callbackLogService.appendIndependent(any())).thenReturn(false);
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.handleCollectionCallback(
                collectionCallbackContext(),
                formRequest(signedCollectionCallback()),
                response);

        assertThat(response.getStatus()).isEqualTo(500);
        assertThat(response.getContentAsString()).isEqualTo("failure");
        verify(callbackLogService, times(1)).appendIndependent(any());
    }

    private CollectionInitiationRequest collectionRequest() {
        return new CollectionInitiationRequest(
                collectionConfig(),
                TRANSACTION_NO,
                BigDecimal.TEN,
                INITIATED_AT,
                URI.create("http://localhost:8080/callback"),
                URI.create("http://localhost:6088/#/fund/deposit"),
                "Deposit " + TRANSACTION_NO);
    }

    private CollectionChannelConfig collectionConfig() {
        return new CollectionChannelConfig(
                "merchant-1",
                "520",
                URI.create("https://provider.test/collection"),
                SECRET);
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

    private TransferInitiationRequest transferRequest() {
        return new TransferInitiationRequest(
                new TransferChannelConfig(
                        "merchant-1",
                        "520",
                        URI.create("https://provider.test/transfer"),
                        SECRET),
                TRANSACTION_NO,
                BigDecimal.TEN,
                INITIATED_AT,
                URI.create("https://merchant.test/transfer-callback"),
                "Withdrawal " + TRANSACTION_NO,
                new TransferRecipient(
                        "NGR044", "Synthetic Recipient", "0000000000"));
    }

    private Map<String, String> signedCollectionResponse(String tradeResult) {
        Map<String, String> response = new LinkedHashMap<>();
        response.put("signType", "MD5");
        response.put("respCode", "SUCCESS");
        response.put("tradeResult", tradeResult);
        response.put("tradeMsg", "request success");
        response.put("mchId", "merchant-1");
        response.put("mchOrderNo", TRANSACTION_NO);
        response.put("oriAmount", "10.00");
        response.put("tradeAmount", "10.00");
        response.put("orderDate", "2026-08-18 01:02:03");
        response.put("orderNo", "provider-1");
        response.put("payInfo", "https://checkout.test/order/provider-1");
        response.put("sign", signer.sign(response, SECRET));
        return response;
    }

    private Map<String, String> signedTransferResponse(String tradeResult) {
        Map<String, String> response = new LinkedHashMap<>();
        response.put("signType", "MD5");
        response.put("respCode", "SUCCESS");
        response.put("errorMsg", null);
        response.put("mchId", "merchant-1");
        response.put("merTransferId", TRANSACTION_NO);
        response.put("transferAmount", "10.00");
        response.put("applyDate", "2026-08-18 01:02:03");
        response.put("tradeNo", "provider-1");
        response.put("tradeResult", tradeResult);
        response.put("sign", signer.sign(response, SECRET));
        return response;
    }

    private ProviderHttpResponse response(Map<String, String> fields)
            throws Exception {
        return ProviderHttpResponse.fromBytes(
                200,
                objectMapper.writeValueAsBytes(fields),
                "application/json");
    }

    private MockHttpServletRequest formRequest(Map<String, String> fields) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContentType("application/x-www-form-urlencoded");
        fields.forEach(request::addParameter);
        return request;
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

    private PaymentSubTransactionResult applied() {
        return new PaymentSubTransactionResult(
                PaymentSubTransactionStatus.APPLIED, 88L);
    }
}
