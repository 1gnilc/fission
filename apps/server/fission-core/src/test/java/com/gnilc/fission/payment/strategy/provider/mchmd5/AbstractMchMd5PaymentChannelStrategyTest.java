package com.gnilc.fission.payment.strategy.provider.mchmd5;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.strategy.callback.CallbackResponseWriter;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionCallbackContext;
import com.gnilc.fission.payment.strategy.initiation.PaymentInitiationRecorder;
import com.gnilc.fission.payment.strategy.query.PaymentOrderQueryRateLimiter;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackExecutor;
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AbstractMchMd5PaymentChannelStrategyTest {
    private static final String TRANSACTION_NO =
            "PT20260825010203000000000";
    private static final String SECRET = "synthetic-secret";
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-08-25T01:02:03Z"), ZoneOffset.UTC);

    @Test
    void verifiedCallbackHookCanStillTakeOverBeforeBindingAndProcessing()
            throws Exception {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        ProviderCallbackLogService callbackLogService =
                mock(ProviderCallbackLogService.class);
        when(callbackLogService.appendIndependent(any())).thenReturn(true);
        PaymentSubTransactionApplication paymentSubTransactionApplication =
                mock(PaymentSubTransactionApplication.class);
        MchMd5Signer signer = new MchMd5Signer();
        TakeoverStrategy strategy = new TakeoverStrategy(
                new ProviderInitiationExchange(
                        httpClient, mock(PaymentInitiationRecorder.class)),
                httpClient,
                mock(PaymentOrderQueryRateLimiter.class),
                signer,
                new ObjectMapper(),
                paymentSubTransactionApplication,
                new ProviderCallbackExecutor(
                        new ObjectMapper(),
                        callbackLogService,
                        new CallbackResponseWriter(),
                        CLOCK),
                CLOCK);
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("signType", "MD5");
        fields.put("sign", signer.sign(fields, SECRET));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setContentType("application/x-www-form-urlencoded");
        fields.forEach(request::addParameter);
        MockHttpServletResponse response = new MockHttpServletResponse();

        strategy.handleCollectionCallback(
                new CollectionCallbackContext(
                        77L,
                        new CollectionCallbackConfig("merchant-1", SECRET),
                        TRANSACTION_NO,
                        BigDecimal.TEN,
                        null),
                request,
                response);

        verifyNoInteractions(paymentSubTransactionApplication);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).isEqualTo("success");
        ArgumentCaptor<ProviderCallbackLogBo> log =
                ArgumentCaptor.forClass(ProviderCallbackLogBo.class);
        verify(callbackLogService).appendIndependent(log.capture());
        assertThat(log.getValue().getResult())
                .isEqualTo(ProviderCallbackLogResult.DUPLICATE);
        assertThat(log.getValue().getMessage()).isEqualTo("TAKEN_OVER");
    }

    private static final class TakeoverStrategy
            extends AbstractMchMd5PaymentChannelStrategy {
        private TakeoverStrategy(
                ProviderInitiationExchange initiationExchange,
                PaymentProviderHttpClient httpClient,
                PaymentOrderQueryRateLimiter orderQueryRateLimiter,
                MchMd5Signer signer,
                ObjectMapper objectMapper,
                PaymentSubTransactionApplication paymentSubTransactionApplication,
                ProviderCallbackExecutor callbackExecutor,
                Clock clock) {
            super(
                    initiationExchange,
                    httpClient,
                    orderQueryRateLimiter,
                    signer,
                    objectMapper,
                    paymentSubTransactionApplication,
                    callbackExecutor,
                    clock);
        }

        @Override
        public PaymentProvider provider() {
            return PaymentProvider.NEKPAY;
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
