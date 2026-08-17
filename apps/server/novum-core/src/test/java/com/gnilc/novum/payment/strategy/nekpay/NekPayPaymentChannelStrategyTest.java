package com.gnilc.novum.payment.strategy.nekpay;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.novum.common.ip2.Ip2LocationService;
import com.gnilc.novum.payment.callback.CallbackProcessingResult;
import com.gnilc.novum.payment.callback.CollectionCallback;
import com.gnilc.novum.payment.callback.CollectionCallbackProcessor;
import com.gnilc.novum.payment.callback.TransferCallbackProcessor;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.novum.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.novum.payment.http.PaymentProviderHttpClient;
import com.gnilc.novum.payment.http.ProviderHttpResponse;
import com.gnilc.novum.payment.service.PaymentTransactionService;
import com.gnilc.novum.payment.service.ProviderCallbackLogService;
import com.gnilc.novum.payment.strategy.CollectionCallbackContext;
import com.gnilc.novum.payment.strategy.CollectionChannelConfig;
import com.gnilc.novum.payment.strategy.CollectionInitiationRequest;
import com.gnilc.novum.payment.strategy.CollectionInitiationResult;
import com.gnilc.novum.payment.strategy.TransferChannelConfig;
import com.gnilc.novum.payment.strategy.TransferInitiationRequest;
import com.gnilc.novum.payment.strategy.TransferInitiationResult;
import com.gnilc.novum.payment.strategy.TransferInitiationStatus;
import com.gnilc.novum.payment.strategy.TransferRecipient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NekPayPaymentChannelStrategyTest {
    private static final Instant INITIATED_AT =
            Instant.parse("2026-08-18T01:02:03Z");
    private static final String TRANSACTION_NO = "PT20260818010203000000000";
    private static final String SECRET = "test-secret";

    private final PaymentProviderHttpClient http =
            mock(PaymentProviderHttpClient.class);
    private final CollectionCallbackProcessor collectionCallbacks =
            mock(CollectionCallbackProcessor.class);
    private final TransferCallbackProcessor transferCallbacks =
            mock(TransferCallbackProcessor.class);
    private final ProviderCallbackLogService callbackLogs =
            mock(ProviderCallbackLogService.class);
    private final PaymentTransactionService transactions =
            mock(PaymentTransactionService.class);
    private final Ip2LocationService ip2Location = mock(Ip2LocationService.class);
    private final NekPaySigner signer = new NekPaySigner();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private NekPayPaymentChannelStrategy strategy;

    @BeforeEach
    void setUp() {
        strategy = new NekPayPaymentChannelStrategy(
                http,
                signer,
                objectMapper,
                collectionCallbacks,
                transferCallbacks,
                callbackLogs,
                transactions,
                ip2Location,
                Clock.fixed(INITIATED_AT, ZoneOffset.UTC));
    }

    @Test
    void initiateCollectionMapsAndVerifiesTheNekPayProtocol() throws Exception {
        Map<String, String> response = new LinkedHashMap<>();
        response.put("signType", "MD5");
        response.put("respCode", "SUCCESS");
        response.put("tradeResult", "1");
        response.put("tradeMsg", "request success");
        response.put("mchId", "merchant-1");
        response.put("mchOrderNo", TRANSACTION_NO);
        response.put("oriAmount", "10.00");
        response.put("tradeAmount", "10.00");
        response.put("orderDate", "2026-08-18 01:02:03");
        response.put("orderNo", "provider-1");
        response.put("payInfo", "https://checkout.test/order/provider-1");
        response.put("sign", signer.sign(response, SECRET));
        when(http.postForm(any(), any())).thenReturn(new ProviderHttpResponse(
                200, objectMapper.writeValueAsString(response)));

        CollectionInitiationResult result = strategy.initiateCollection(
                collectionRequest());

        assertThat(result.checkoutUrl()).isEqualTo(
                URI.create("https://checkout.test/order/provider-1"));
        assertThat(result.providerTransactionNo()).isEqualTo("provider-1");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, String>> fields =
                ArgumentCaptor.forClass(Map.class);
        verify(http).postForm(
                org.mockito.ArgumentMatchers.eq(
                        URI.create("https://provider.test/collection")),
                fields.capture());
        assertThat(fields.getValue())
                .containsEntry("pay_type", "520")
                .containsEntry("bank_code", "NGR044")
                .containsEntry("trade_amount", "10.00")
                .containsEntry("goods_name", "Deposit " + TRANSACTION_NO)
                .containsEntry("sign_type", "MD5");
        assertThat(signer.verify(
                fields.getValue(), SECRET, fields.getValue().get("sign"))).isTrue();
    }

    @Test
    void initiateTransferTreatsProviderFailAsUncertain() {
        when(http.postForm(any(), any())).thenReturn(new ProviderHttpResponse(
                200, "{\"respCode\":\"FAIL\",\"errorMsg\":"
                        + "\"pending account=0000000000 sign=secret-value\"}"));

        TransferInitiationResult result = strategy.initiateTransfer(
                transferRequest());

        assertThat(result.status()).isEqualTo(TransferInitiationStatus.UNCERTAIN);
        assertThat(result.providerTransactionNo()).isNull();
        assertThat(result.errorMessage())
                .contains("NekPay: pending")
                .contains("account=[REDACTED]")
                .contains("sign=[REDACTED]")
                .doesNotContain("0000000000")
                .doesNotContain("secret-value");
    }

    @Test
    void transportObjectsRedactSecretsAndAccountNumbersFromStringOutput() {
        assertThat(collectionRequest().toString()).doesNotContain(SECRET);
        assertThat(transferRequest().toString())
                .doesNotContain(SECRET)
                .doesNotContain("0000000000");
    }

    @Test
    void handleCollectionCallbackVerifiesBeforeProcessingAndRedactsTheLog()
            throws Exception {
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
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContentType("application/x-www-form-urlencoded");
        fields.forEach(request::addParameter);
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(collectionCallbacks.process(any()))
                .thenReturn(CallbackProcessingResult.APPLIED);
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(77L);
        when(transactions.getByTransactionNo(TRANSACTION_NO, false))
                .thenReturn(transaction);
        when(callbackLogs.appendIndependent(any())).thenReturn(true);
        when(ip2Location.getRequestIp()).thenReturn("127.0.0.1");

        strategy.handleCollectionCallback(
                new CollectionCallbackContext(
                        new CollectionChannelConfig(
                                "merchant-1",
                                "520",
                                URI.create("https://provider.test/collection"),
                                SECRET),
                        TRANSACTION_NO,
                        new BigDecimal("10.00"),
                        INITIATED_AT,
                        "provider-1"),
                request,
                response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).isEqualTo("success");
        ArgumentCaptor<CollectionCallback> callback =
                ArgumentCaptor.forClass(CollectionCallback.class);
        verify(collectionCallbacks).process(callback.capture());
        assertThat(callback.getValue().transactionNo()).isEqualTo(TRANSACTION_NO);
        assertThat(callback.getValue().collectedAmount())
                .isEqualByComparingTo("10.00");
        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogs).appendIndependent(log.capture());
        assertThat(log.getValue().getPaymentTransactionId()).isEqualTo(77L);
        assertThat(log.getValue().getResult())
                .isEqualTo(ProviderCallbackLogResult.APPLIED);
        assertThat(log.getValue().getPayload())
                .doesNotContain(fields.get("sign"))
                .contains("sign=%5BREDACTED%5D");
    }

    private CollectionInitiationRequest collectionRequest() {
        return new CollectionInitiationRequest(
                new CollectionChannelConfig(
                        "merchant-1",
                        "520",
                        URI.create("https://provider.test/collection"),
                        SECRET),
                TRANSACTION_NO,
                new BigDecimal("10.00"),
                INITIATED_AT,
                URI.create("https://callback.test/provider-callback/collection/"
                        + TRANSACTION_NO),
                URI.create("https://mobile.test/deposit"),
                "Deposit " + TRANSACTION_NO);
    }

    private TransferInitiationRequest transferRequest() {
        return new TransferInitiationRequest(
                new TransferChannelConfig(
                        "merchant-1",
                        "520",
                        URI.create("https://provider.test/transfer"),
                        SECRET),
                TRANSACTION_NO,
                new BigDecimal("10.00"),
                INITIATED_AT,
                URI.create("https://callback.test/provider-callback/transfer/"
                        + TRANSACTION_NO),
                "Withdrawal " + TRANSACTION_NO,
                new TransferRecipient("NGR044", "Test Recipient", "0000000000"));
    }
}
