package com.gnilc.fission.payment.strategy.nekpay;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.payment.callback.CollectionCallbackProcessor;
import com.gnilc.fission.payment.callback.TransferCallbackProcessor;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.http.PaymentProviderHttpClient;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.payment.strategy.CollectionOrderQueryRequest;
import com.gnilc.fission.payment.strategy.CollectionOrderQueryResult;
import com.gnilc.fission.payment.strategy.PaymentInitiationRecorder;
import com.gnilc.fission.payment.strategy.PaymentOrderQueryRateLimiter;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryException;
import com.gnilc.fission.payment.strategy.mchmd5.AbstractMchMd5PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.mchmd5.CallbackResponseWriter;
import com.gnilc.fission.payment.strategy.mchmd5.InvalidPaymentCallbackException;
import com.gnilc.fission.payment.strategy.mchmd5.MchMd5Signer;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * NekPay 的 MCH-MD5 具体实现，只覆盖与公共协议不同的字段和结果语义。
 */
@Component
public final class NekPayPaymentChannelStrategy
        extends AbstractMchMd5PaymentChannelStrategy {
    private static final String COLLECTION_BANK_CODE = "NGR044";

    public NekPayPaymentChannelStrategy(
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
        return PaymentProvider.NEKPAY;
    }

    @Override
    public CollectionOrderQueryResult queryCollectionOrder(
            CollectionOrderQueryRequest request)
            throws PaymentQueryException {
        return executeCollectionOrderQuery(request);
    }

    @Override
    protected void beforeInitiationSigning(InitiationContext context) {
        if (context.getOperation() == PaymentOperation.COLLECTION) {
            // NekPay 代收固定要求 NGR044；WatchPay 不提交该字段。
            context.getRequestFields().put(
                    "bank_code", COLLECTION_BANK_CODE);
        }
    }

    @Override
    protected void afterCallbackVerified(CallbackContext context)
            throws InvalidPaymentCallbackException {
        if (context.getOperation() == PaymentOperation.TRANSFER
                && "3".equals(context.getCallbackFields()
                .get("tradeResult"))) {
            // NekPay 将 3 定义为最终失败，归一化后复用父类失败处理。
            context.getCallbackFields().put("tradeResult", "2");
        }
    }
}
