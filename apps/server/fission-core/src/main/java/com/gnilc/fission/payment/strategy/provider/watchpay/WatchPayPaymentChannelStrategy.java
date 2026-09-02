package com.gnilc.fission.payment.strategy.provider.watchpay;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.strategy.query.PaymentOrderQueryRateLimiter;
import com.gnilc.fission.payment.strategy.callback.ProviderCallbackExecutor;
import com.gnilc.fission.payment.strategy.initiation.ProviderInitiationExchange;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.strategy.provider.mchmd5.AbstractMchMd5PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.provider.mchmd5.MchMd5Signer;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * WatchPay 的 MCH-MD5 具体实现；代收订单查询沿用默认“不支持”行为。
 */
@Component
public final class WatchPayPaymentChannelStrategy
        extends AbstractMchMd5PaymentChannelStrategy {
    public WatchPayPaymentChannelStrategy(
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
        return PaymentProvider.WATCHPAY;
    }

}
