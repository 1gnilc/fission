package com.gnilc.fission.payment.strategy.initiation;

/**
 * 发起支付时保存最近一次请求和响应原文的窄接口，不负责交易状态迁移。
 */
public interface PaymentInitiationRecorder {
    /** 在 Provider I/O 开始前保存完整 Request Data。 */
    void recordRequest(String transactionNo, String requestData);

    /** 在解析、验签响应前保存完整 Response Data。 */
    void recordResponse(String transactionNo, String responseData);
}
