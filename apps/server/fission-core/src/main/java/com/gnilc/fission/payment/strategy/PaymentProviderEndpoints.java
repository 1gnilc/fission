package com.gnilc.fission.payment.strategy;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Value;

import java.net.URI;
import java.util.Map;

/** Provider-owned protocol addresses; absent query addresses mean unsupported operations. */
@Value
public class PaymentProviderEndpoints {
    private static final String KAKA_GATEWAY = "https://kaka126.com/api/v1/payment/";
    private static final Map<PaymentProvider, PaymentProviderEndpoints> PROVIDERS = Map.of(
            PaymentProvider.NEKPAY, paths("https://api.nekpayment.com",
                    "/pay/web", "/pay/transfer", "/query/order", "/query/transfer", "/query/balance", null),
            PaymentProvider.WATCHPAY, paths("https://api.watchglb.com",
                    "/pay/web", "/pay/transfer", null, "/query/transfer", "/query/balance", null),
            PaymentProvider.SUPPAY, paths("https://api.suppay.net",
                    "/Api/Api/Create", "/Api/Api/OutCreate", null, null, "/Api/Api/getbalance", null),
            PaymentProvider.SHPAY, paths("https://transapi.shpays.com",
                    "/v1/trans/payIn", "/v1/trans/payOut", "/v1/trans/payQuery", "/v1/trans/payQuery",
                    "/v1/trans/appAvailableAmt", "/v1/trans/payBanks"),
            PaymentProvider.KAKAPAY, paths(KAKA_GATEWAY, "", "", "", "", "", null),
            PaymentProvider.XINGQIUPAY, paths("https://openapi.xingqiupay.com",
                    "/openapi/payin/create", "/openapi/payout/create", "/openapi/payin/query",
                    "/openapi/payout/query", "/openapi/balance", "/openapi/payout/banks"),
            PaymentProvider.DXPAY, paths("https://global-api.dx-sys.top/merchantinterApi",
                    "/GJpaymentController/payment", "/GJpayoutController/payout",
                    "/GJQueryController/query", "/GJQueryController/query",
                    "/QueryYueController/yuequery", null),
            PaymentProvider.ALLPAY, paths("https://qualityintekk.nigeriaall.com",
                    "/kk/api/v2/repay/init", "/kk/api/disbursement",
                    "/kk/api/repay/single/summary", "/kk/api/disbursement/single/summary",
                    "/kk/api/merchant/balance", null));

    URI collection;
    URI transfer;
    URI collectionOrderQuery;
    URI transferOrderQuery;
    URI mchBalanceQuery;
    URI bankListQuery;

    public static PaymentProviderEndpoints forProvider(PaymentProvider provider) {
        PaymentProviderEndpoints endpoints = PROVIDERS.get(provider);
        if (endpoints == null) {
            throw new IllegalArgumentException("Payment Provider has no protocol endpoints");
        }
        return endpoints;
    }

    private static PaymentProviderEndpoints paths(String base, String collection, String transfer,
            String collectionQuery, String transferQuery, String balance, String banks) {
        return new PaymentProviderEndpoints(uri(base, collection), uri(base, transfer),
                uri(base, collectionQuery), uri(base, transferQuery), uri(base, balance), uri(base, banks));
    }

    private static URI uri(String base, String path) {
        return path == null ? null : URI.create(base + path);
    }
}
