package com.gnilc.fission.payment.http;

import java.net.URI;

/** 支付协议使用的 HTTP 外呼契约，返回有界完整响应，只把已识别传输问题表达为受检异常。 */
public interface PaymentProviderHttpClient {
    /** 以 UTF-8 表单发送 POST，并返回有界读取后的完整响应。 */
    ProviderHttpResponse postForm(URI endpoint, String body)
            throws PaymentProviderTransportException;

    /** 以 UTF-8 JSON 发送 POST，保留完整有界响应；HTTP 状态的支付业务含义由协议调用方判断。 */
    ProviderHttpResponse postJson(URI endpoint, String body)
            throws PaymentProviderTransportException;

    /** 发送 GET 并返回完整有界响应；不能把查询超时转换为空结果或成功状态。 */
    ProviderHttpResponse get(URI endpoint)
            throws PaymentProviderTransportException;
}
