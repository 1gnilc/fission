package com.gnilc.fission.payment.strategy.provider.nekpay;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.http.ProviderHttpResponse;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.payment.strategy.callback.CallbackResponseWriter;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackExecutor;
import com.gnilc.fission.payment.strategy.collection.CollectionChannelConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.initiation.PaymentInitiationRecorder;
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import com.gnilc.fission.payment.strategy.provider.mchmd5.MchMd5Signer;
import com.gnilc.fission.payment.strategy.query.PaymentOrderQueryRateLimiter;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.query.QueryRateLimitDecision;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackConfig;
import com.gnilc.fission.payment.strategy.transfer.TransferCallbackContext;
import org.junit.jupiter.api.BeforeEach;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 验证 NekPay 相对共享模板的银行字段及失败状态差异，保留协议特例的归属。 */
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
    void collectionInitiationAddsTheNekPayBankCode() throws Exception {
        when(httpClient.postForm(any(), any())).thenReturn(response(
                signedCollectionResponse()));

        strategy.initiateCollection(collectionRequest());

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(httpClient).postForm(any(), body.capture());
        assertThat(decodeForm(body.getValue()))
                .containsEntry("bank_code", "NGR044");
    }

    @Test
    void collectionOrderQueryUsesTheMchMd5Template() throws Exception {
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

        strategy.queryCollectionOrder(new CollectionOrderQueryRequest(
                new PaymentQueryConfig(
                        "merchant-1",
                        "520",
                        URI.create(
                                "https://query.example.test/custom-collection-status"),
                        SECRET),
                TRANSACTION_NO,
                BigDecimal.TEN,
                INITIATED_AT,
                "provider-1"));

        verify(httpClient).postForm(
                eq(URI.create(
                        "https://query.example.test/custom-collection-status")),
                any());
        verify(orderQueryRateLimiter).acquire(TRANSACTION_NO);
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
        when(subTransactions.apply(any())).thenReturn(applied());

        strategy.handleTransferCallback(
                new TransferCallbackContext(
                        77L,
                        new TransferCallbackConfig("merchant-1", SECRET),
                        TRANSACTION_NO,
                        BigDecimal.TEN,
                        "provider-1"),
                formRequest(fields),
                new MockHttpServletResponse());

        ArgumentCaptor<VerifiedPaymentSubTransaction> callback =
                ArgumentCaptor.forClass(VerifiedPaymentSubTransaction.class);
        verify(subTransactions).apply(callback.capture());
        assertThat(callback.getValue().getOutcome())
                .isEqualTo(PaymentSubTransactionOutcome.FAILED);
    }

    private CollectionInitiationRequest collectionRequest() {
        return new CollectionInitiationRequest(
                new CollectionChannelConfig(
                        "merchant-1",
                        "520",
                        URI.create("https://provider.test/collection"),
                        SECRET),
                TRANSACTION_NO,
                BigDecimal.TEN,
                INITIATED_AT,
                URI.create("http://localhost:8080/callback"),
                URI.create("http://localhost:6088/#/fund/deposit"),
                "Deposit " + TRANSACTION_NO);
    }

    private Map<String, String> signedCollectionResponse() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("signType", "MD5");
        fields.put("respCode", "SUCCESS");
        fields.put("tradeResult", "1");
        fields.put("tradeMsg", "request success");
        fields.put("mchId", "merchant-1");
        fields.put("mchOrderNo", TRANSACTION_NO);
        fields.put("oriAmount", "10.00");
        fields.put("tradeAmount", "10.00");
        fields.put("orderDate", "2026-08-18 01:02:03");
        fields.put("orderNo", "provider-1");
        fields.put("payInfo", "https://checkout.test/order/provider-1");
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

    private PaymentSubTransactionResult applied() {
        return new PaymentSubTransactionResult(
                PaymentSubTransactionStatus.APPLIED, 88L);
    }
}
