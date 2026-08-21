package com.gnilc.novum.payment.strategy.watchpay;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.novum.payment.callback.CollectionCallbackProcessor;
import com.gnilc.novum.payment.callback.TransferCallbackProcessor;
import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import com.gnilc.novum.payment.http.PaymentProviderHttpClient;
import com.gnilc.novum.payment.service.ProviderCallbackLogService;
import com.gnilc.novum.payment.strategy.PaymentInitiationRecorder;
import com.gnilc.novum.payment.strategy.PaymentOrderQueryRateLimiter;
import com.gnilc.novum.payment.strategy.mchmd5.AbstractMchMd5PaymentChannelStrategy;
import com.gnilc.novum.payment.strategy.mchmd5.CallbackResponseWriter;
import com.gnilc.novum.payment.strategy.mchmd5.MchMd5Signer;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * WatchPay 的 MCH-MD5 具体实现；代收订单查询沿用默认“不支持”行为。
 */
@Component
public final class WatchPayPaymentChannelStrategy
        extends AbstractMchMd5PaymentChannelStrategy {
    public WatchPayPaymentChannelStrategy(
            PaymentProviderHttpClient httpClient,
            PaymentInitiationRecorder initiationRecorder,
            PaymentOrderQueryRateLimiter orderQueryRateLimiter,
            MchMd5Signer signer,
            ObjectMapper objectMapper,
            CollectionCallbackProcessor collectionCallbackProcessor,
            TransferCallbackProcessor transferCallbackProcessor,
            ProviderCallbackLogService callbackLogService,
            CallbackResponseWriter callbackResponseWriter,
            Clock clock) {
        super(
                httpClient,
                initiationRecorder,
                orderQueryRateLimiter,
                signer,
                objectMapper,
                collectionCallbackProcessor,
                transferCallbackProcessor,
                callbackLogService,
                callbackResponseWriter,
                clock);
    }

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.WATCHPAY;
    }

}
