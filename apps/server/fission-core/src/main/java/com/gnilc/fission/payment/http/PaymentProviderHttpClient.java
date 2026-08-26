package com.gnilc.fission.payment.http;

import java.net.URI;

/** 支付 Strategy 使用的表单 HTTP Port，只暴露已识别的传输失败。 */
public interface PaymentProviderHttpClient {
    /** 以 UTF-8 表单发送 POST，并返回有界读取后的完整响应。 */
    ProviderHttpResponse postForm(URI endpoint, String body)
            throws PaymentProviderTransportException;

    ProviderHttpResponse postJson(URI endpoint, String body)
            throws PaymentProviderTransportException;

    ProviderHttpResponse get(URI endpoint)
            throws PaymentProviderTransportException;
}
