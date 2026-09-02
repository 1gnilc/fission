package com.gnilc.fission.payment.strategy.provider.watchpay;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.PaymentProviderTransportException;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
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
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryRequest;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderQueryResult;
import com.gnilc.fission.payment.strategy.transfer.TransferOrderStatus;
import com.gnilc.fission.payment.strategy.transfer.TransferRecipient;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationNotSentException;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationUncertainException;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryExecutionException;
import com.gnilc.fission.payment.strategy.exception.UnsupportedPaymentQueryException;
import com.gnilc.fission.payment.strategy.provider.mchmd5.MchMd5Signer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WatchPayPaymentChannelStrategyTest {
    private static final Instant INITIATED_AT =
            Instant.parse("2026-08-18T01:02:03Z");
    private static final String TRANSACTION_NO =
            "PT20260818010203000000000";

    private final PaymentProviderHttpClient httpClient =
            mock(PaymentProviderHttpClient.class);
    private final PaymentInitiationRecorder initiationRecorder =
            mock(PaymentInitiationRecorder.class);
    private final PaymentOrderQueryRateLimiter orderQueryRateLimiter =
            mock(PaymentOrderQueryRateLimiter.class);
    private final MchMd5Signer signer = new MchMd5Signer();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private WatchPayPaymentChannelStrategy strategy;

    @BeforeEach
    void setUp() {
        when(orderQueryRateLimiter.acquire(any()))
                .thenReturn(QueryRateLimitDecision.allowed());
        strategy = new WatchPayPaymentChannelStrategy(
                new ProviderInitiationExchange(
                        httpClient, initiationRecorder),
                httpClient,
                orderQueryRateLimiter,
                signer,
                objectMapper,
                mock(PaymentSubTransactionApplication.class),
                new ProviderCallbackExecutor(
                        objectMapper,
                        mock(ProviderCallbackLogService.class),
                        new CallbackResponseWriter(),
                        Clock.fixed(INITIATED_AT, ZoneOffset.UTC)),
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
        when(httpClient.postForm(any(), any())).thenThrow(
                new PaymentProviderTransportException(
                        "transport unavailable"));

        assertThatThrownBy(() -> strategy.initiateTransfer(
                transferRequest(new BigDecimal("10.00"))))
                .isInstanceOf(PaymentInitiationUncertainException.class);

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(httpClient).postForm(any(), body.capture());
        assertThat(decodeForm(body.getValue()))
                .containsEntry("transfer_amount", "10")
                .containsEntry("sign_type", "MD5");
        verify(initiationRecorder).recordRequest(
                TRANSACTION_NO, body.getValue());
    }

    @Test
    void missingInitiationResponseRemainsALegalUncertainFailure()
            throws Exception {
        when(httpClient.postForm(any(), any())).thenReturn(
                ProviderHttpResponse.fromBytes(
                        200, null, "application/json"));

        assertThatThrownBy(() -> strategy.initiateTransfer(
                transferRequest(new BigDecimal("10.00"))))
                .isInstanceOf(PaymentInitiationUncertainException.class)
                .hasMessage(
                        "Provider initiation HTTP response body is missing");
    }

    @Test
    void nonSuccessfulInitiationResponseRemainsALegalUncertainFailure()
            throws Exception {
        ProviderHttpResponse response = ProviderHttpResponse.fromBytes(
                503,
                "temporarily unavailable".getBytes(StandardCharsets.UTF_8),
                "text/plain");
        when(httpClient.postForm(any(), any())).thenReturn(response);

        assertThatThrownBy(() -> strategy.initiateTransfer(
                transferRequest(new BigDecimal("10.00"))))
                .isInstanceOf(PaymentInitiationUncertainException.class)
                .hasMessage(
                        "Provider initiation HTTP status is not successful");

        verify(initiationRecorder).recordResponse(
                TRANSACTION_NO, response.getBody());
    }

    @Test
    void collectionOrderQueryIsUnsupportedBeforeProviderIo() {
        assertThatThrownBy(() -> strategy.queryCollectionOrder(
                new CollectionOrderQueryRequest(
                        new PaymentQueryConfig(
                                "merchant-1",
                                "520",
                                URI.create("https://provider.test/pay/web"),
                                "secret"),
                        TRANSACTION_NO,
                        BigDecimal.TEN,
                        INITIATED_AT,
                        null)))
                .isInstanceOf(UnsupportedPaymentQueryException.class);

        verifyNoInteractions(httpClient, initiationRecorder);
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
    void transferQueryDistinguishesMissingSnapshotFacts() {
        PaymentQueryConfig config = transferQueryConfig(
                "merchant-1", "secret");

        assertThatThrownBy(() -> strategy.queryTransferOrder(
                new TransferOrderQueryRequest(
                        config,
                        TRANSACTION_NO,
                        null,
                        INITIATED_AT,
                        null)))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage("MchMd5 Transfer Order Query Amount is missing");
        assertThatThrownBy(() -> strategy.queryTransferOrder(
                new TransferOrderQueryRequest(
                        config,
                        TRANSACTION_NO,
                        BigDecimal.TEN,
                        null,
                        null)))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage(
                        "MchMd5 Transfer Order Query Initiated At is missing");
        assertThatThrownBy(() -> strategy.queryTransferOrder(
                new TransferOrderQueryRequest(
                        transferQueryConfig(null, "secret"),
                        TRANSACTION_NO,
                        BigDecimal.TEN,
                        INITIATED_AT,
                        null)))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage(
                        "MchMd5 Transfer Order Query Merchant ID is missing");
        assertThatThrownBy(() -> strategy.queryTransferOrder(
                new TransferOrderQueryRequest(
                        transferQueryConfig("merchant-1", null),
                        TRANSACTION_NO,
                        BigDecimal.TEN,
                        INITIATED_AT,
                        null)))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage("MchMd5 Transfer Order Query Secret is missing");
        assertThatThrownBy(() -> strategy.queryTransferOrder(
                new TransferOrderQueryRequest(
                        config,
                        null,
                        BigDecimal.TEN,
                        INITIATED_AT,
                        null)))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage(
                        "MchMd5 Transfer Order Query Payment Transaction Number is missing");

        verifyNoInteractions(httpClient);
    }

    @Test
    void queryDistinguishesMissingResponseBodyAndHttpStatus() throws Exception {
        ProviderHttpResponse missingBody = ProviderHttpResponse.fromBytes(
                200, null, "application/json");
        ProviderHttpResponse failedStatus = ProviderHttpResponse.fromBytes(
                503,
                "unavailable".getBytes(StandardCharsets.UTF_8),
                "text/plain");
        when(httpClient.postForm(any(), any()))
                .thenReturn(null, missingBody, failedStatus);

        assertThatThrownBy(() -> strategy.queryTransferOrder(validTransferQuery()))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage("MchMd5 Provider HTTP response is missing");
        assertThatThrownBy(() -> strategy.queryTransferOrder(validTransferQuery()))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage("MchMd5 Provider HTTP response body is missing");
        assertThatThrownBy(() -> strategy.queryTransferOrder(validTransferQuery()))
                .isInstanceOf(PaymentQueryExecutionException.class)
                .cause()
                .hasMessage("MchMd5 Provider HTTP status is not successful");
    }

    @Test
    void queryAmountMismatchIsNotReportedAsAMissingExpectedAmount()
            throws Exception {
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
}
