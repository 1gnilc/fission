package com.gnilc.fission.payment.strategy.provider.watchpay;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.strategy.callback.CallbackResponseWriter;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackExecutor;
import com.gnilc.fission.payment.strategy.collection.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.exception.UnsupportedPaymentQueryException;
import com.gnilc.fission.payment.strategy.initiation.PaymentInitiationRecorder;
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import com.gnilc.fission.payment.strategy.provider.mchmd5.MchMd5Signer;
import com.gnilc.fission.payment.strategy.query.PaymentOrderQueryRateLimiter;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/** 验证 WatchPay 未提供的代收查询能力在 Provider 外呼前明确失败。 */
class WatchPayPaymentChannelStrategyTest {
    @Test
    void collectionOrderQueryIsUnsupportedBeforeProviderIo() {
        PaymentProviderHttpClient httpClient =
                mock(PaymentProviderHttpClient.class);
        ObjectMapper objectMapper = new ObjectMapper();
        Clock clock = Clock.systemUTC();
        WatchPayPaymentChannelStrategy strategy =
                new WatchPayPaymentChannelStrategy(
                        new ProviderInitiationExchange(
                                httpClient,
                                mock(PaymentInitiationRecorder.class)),
                        httpClient,
                        mock(PaymentOrderQueryRateLimiter.class),
                        new MchMd5Signer(),
                        objectMapper,
                        mock(PaymentSubTransactionApplication.class),
                        new ProviderCallbackExecutor(
                                objectMapper,
                                mock(ProviderCallbackLogService.class),
                                new CallbackResponseWriter(),
                                clock),
                        clock);

        assertThatThrownBy(() -> strategy.queryCollectionOrder(
                new CollectionOrderQueryRequest(
                        new PaymentQueryConfig(
                                "merchant-1",
                                "520",
                                URI.create("https://provider.test/pay/web"),
                                "secret"),
                        "PT20260818010203000000000",
                        BigDecimal.TEN,
                        Instant.parse("2026-08-18T01:02:03Z"),
                        null)))
                .isInstanceOf(UnsupportedPaymentQueryException.class);

        verifyNoInteractions(httpClient);
    }
}
